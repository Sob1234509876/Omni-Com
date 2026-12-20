<script setup lang="ts">
import { computed, reactive, ref } from "vue";
import { useI18n } from "vue-i18n";
import RecipePicker from "./RecipePicker.vue";
import {
  commandPauseOrders,
  commandResumeOrders,
  commandCancelOrders,
} from "../game/commands";
import type { OcFactoryDetail, OcInventoryDetail } from "../api/types";
import {
  buildPlacing,
  entityDetails,
  orderSnapshots,
  pendingTransfer,
  portals,
  selectedIds,
  uiVersion,
  entities,
  buildings,
} from "../game/state";
import { capsOfType, displayNameOfItem, displayNameOfKey, displayNameOfType, itemCapsOf } from "../game/registry";
import { resolveTextureUrl } from "../game/textures";
import {
  commandPortal,
  commandProduce,
  commandTrain,
  commandUnload,
} from "../game/commands";
import { PANEL_SHRINK_PREFIX } from "../game/constants";

/**
 * 底部选择面板：每个选中的类型一条目（多选同型只渲染代表性单位详情，命令对
 * 全部可执行者逐个发送）。条目内容按实时实例详情 / 类型能力提示渲染：
 * Factory → 生产/训练；Carrier → 载货 + 卸下；Inventory → 物品（可拖拽到画布
 * 单位上发 TRANSFER）；Building → 建造放置。建筑条目同款段落走建筑行详情
 * （工厂 → 生产/训练 + 库存 → 拖拽转出，componentId/库存 id 用建筑行携带的实例 id）。
 * 每条目左上角 +/− 收缩，按类型名持久化到 localStorage（键 oc.panel-shrink.<typeName>）。
 */
const { t } = useI18n();

interface SelectionEntry {
  typeName: string;
  representativeId: number;
  count: number;
  isBuilding: boolean;
}

const selection = computed<SelectionEntry[]>(() => {
  void uiVersion.value;
  const seen = new Map<string, SelectionEntry>();
  for (const id of selectedIds.value) {
    const live = entities.get(id) ?? buildings.get(id);
    if (live === undefined) continue;
    const existing = seen.get(live.typeName);
    if (existing === undefined) {
      seen.set(live.typeName, {
        typeName: live.typeName,
        representativeId: id,
        count: 1,
        isBuilding: buildings.has(id),
      });
    } else {
      existing.count++;
    }
  }
  return Array.from(seen.values());
});

/* ---------- 收缩（按类型持久化） ---------- */
const shrunk = reactive<Record<string, boolean>>({});

function isShrunk(typeName: string): boolean {
  if (shrunk[typeName] === undefined) {
    shrunk[typeName] = localStorage.getItem(PANEL_SHRINK_PREFIX + typeName) === "1";
  }
  return shrunk[typeName] ?? false;
}

function toggleShrink(typeName: string): void {
  const next = !isShrunk(typeName);
  shrunk[typeName] = next;
  if (next) localStorage.setItem(PANEL_SHRINK_PREFIX + typeName, "1");
  else localStorage.removeItem(PANEL_SHRINK_PREFIX + typeName);
}

/* ---------- 生产 / 训练 ---------- */
const amountDraft = reactive<Record<string, string>>({});
const produceRecipe = reactive<Record<string, string>>({});
const trainRecipe = reactive<Record<string, string>>({});
const buildRecipe = ref<string | null>(null);

function factoryInfo(typeName: string, representativeId: number) {
  const details = entityDetails.get(representativeId)?.factory;
  if (details !== undefined) return details;
  return capsOfType(typeName).factory ?? null;
}

/** 建筑行工厂详情（buildings Map 条目上的实时实例详情；无 = null） */
function buildingFactoryOf(representativeId: number): OcFactoryDetail | null {
  return buildings.get(representativeId)?.factory ?? null;
}

/** 默认生产数量：建筑条目读建筑行工厂详情，实体条目读实例详情/类型能力提示 */
function batchSizeOf(entry: SelectionEntry): string {
  const factory = entry.isBuilding
    ? buildingFactoryOf(entry.representativeId)
    : factoryInfo(entry.typeName, entry.representativeId);
  return factory?.batchSize ?? "1";
}

function amountOf(entry: SelectionEntry): string {
  return amountDraft[entry.typeName] ?? batchSizeOf(entry);
}

function setAmount(entry: SelectionEntry, value: string): void {
  amountDraft[entry.typeName] = value;
}

function onProduce(entry: SelectionEntry, recipeName: string | null): void {
  if (recipeName === null) return;
  const factoryId = factoryInfo(entry.typeName, entry.representativeId)?.id;
  if (factoryId === undefined) return;
  commandProduce(entry.representativeId, factoryId, recipeName, amountOf(entry) || "1");
}

function onTrain(entry: SelectionEntry, recipeName: string | null): void {
  if (recipeName === null) return;
  const factoryId = factoryInfo(entry.typeName, entry.representativeId)?.id;
  if (factoryId === undefined) return;
  commandTrain(entry.representativeId, factoryId, recipeName);
}

/* ---------- 载货 / 卸下 ---------- */
function cargoOf(representativeId: number): Array<{ typeName: string; count: number }> {
  return entityDetails.get(representativeId)?.carrier?.cargo ?? [];
}

/* ---------- 库存（可拖拽转移） ---------- */
/** 库存列表：实体条目读详情镜像，建筑条目读建筑行详情（TRANSFER 拖拽两路同款） */
function inventoriesOf(entry: SelectionEntry): OcInventoryDetail[] {
  return entry.isBuilding
    ? (buildings.get(entry.representativeId)?.inventories ?? [])
    : (entityDetails.get(entry.representativeId)?.inventories ?? []);
}

/* ---------- 物品图标（服务端下发 iconUrl，缺席 fa-icon 兜底） ---------- */
/** 物品名 → 图标完整 URL（item registry 条目带 iconUrl 时经请求层解析；否则 null） */
function itemIconUrl(itemName: string): string | null {
  const iconUrl = itemCapsOf(itemName).iconUrl;
  return iconUrl === undefined ? null : resolveTextureUrl(iconUrl);
}

/** 配方键 → 显示名（注册表 displayName，缺席回退键本身；placeHint 用） */
function onDragStart(
  entry: SelectionEntry,
  item: { name: string; amount: string },
  event: DragEvent,
  inventoryId: number,
): void {
  pendingTransfer.value = {
    sourceEntityId: entry.representativeId,
    sourceInventoryId: inventoryId,
    itemName: item.name,
    amount: item.amount,
  };
  if (event.dataTransfer !== null) {
    event.dataTransfer.setData("text/plain", item.name);
    event.dataTransfer.effectAllowed = "move";
  }
}

/* ---------- 建造放置 ---------- */
function startBuild(recipeName: string | null): void {
  if (recipeName === null) return;
  buildPlacing.value = recipeName;
  buildRecipe.value = recipeName;
}

/* ---------- 订单状态 ----------
 * 面单一行聚合当前订单的全部可见信息：「订单: 类型 · 状态 · 进度% · +N 排队」。
 * 数据源 orderSnapshots（REST 快照 + WS order-update 热更新）：current.type 映射
 * oc.game.orderType.* 类型标签，state 映射 oc.game.orderState.*（dropped = 失败），
 * running 态追加 fraction 百分比，pending > 0 时追加排队计数。
 */
/** 订单类型 wire 名 → i18n key（服务端 typeName 兜底是类名，未知类型直接显示原始值） */
const ORDER_TYPE_KEYS: Record<string, string> = {
  move: "oc.game.orderType.move",
  "attack-move": "oc.game.orderType.attackMove",
  attack: "oc.game.orderType.attack",
  produce: "oc.game.orderType.produce",
  train: "oc.game.orderType.train",
  build: "oc.game.orderType.build",
  board: "oc.game.orderType.board",
  debark: "oc.game.orderType.debark",
  load: "oc.game.orderType.load",
  unload: "oc.game.orderType.unload",
  action: "oc.game.orderType.action",
};

function orderLabel(representativeId: number): string {
  void uiVersion.value; // 快照 Map 非响应式：依赖 uiVersion bump 触发重算
  const snapshot = orderSnapshots.get(representativeId);
  const parts: string[] = [];
  const type = snapshot?.current?.type;
  if (type !== undefined) {
    const key = ORDER_TYPE_KEYS[type];
    parts.push(key === undefined ? type : t(key));
  }
  parts.push(t(`oc.game.orderState.${snapshot?.state ?? "none"}`));
  if (snapshot !== undefined && snapshot.current !== null && snapshot.state === "running") {
    parts.push(`${Math.round(snapshot.fraction * 100)}%`);
  }
  const pendingCount = snapshot?.pending.length ?? 0;
  if (pendingCount > 0) parts.push(t("oc.game.orderState.queueCount", { count: pendingCount }));
  return parts.join(" · ");
}

/* ---------- 订单队列控制（暂停/恢复/取消全部） ---------- */
/** 建造/生产/训练三类订单的运行或暂停态才显示控制组 */
const PRODUCTION_ORDER_TYPES = new Set(["build", "produce", "train"]);

function orderSnapshotOf(id: number) {
  return orderSnapshots.get(id) ?? null;
}

function orderControlsVisible(id: number): boolean {
  const snapshot = orderSnapshotOf(id);
  if (snapshot === null || snapshot.current === null) return false;
  return PRODUCTION_ORDER_TYPES.has(snapshot.current.type);
}

function orderPaused(id: number): boolean {
  return orderSnapshotOf(id)?.paused === true;
}

/* ---------- 进入传送门 ---------- */
/** 代表性单位 1.5 瓦内且有已放置传送门时返回其组件 id（PORTAL 命令槽位） */
function nearPortalId(representativeId: number): number | null {
  const live = entities.get(representativeId);
  if (live === undefined) return null;
  let nearest: number | null = null;
  let best = 1.5 * 1.5;
  for (const portal of portals.values()) {
    if (portal.dimensionId !== live.dimensionId) continue;
    const dx = portal.x + 0.5 - live.x;
    const dy = portal.y + 0.5 - live.y;
    const d2 = dx * dx + dy * dy;
    if (d2 <= best) {
      best = d2;
      nearest = portal.id;
    }
  }
  return nearest;
}

function onEnterPortal(entry: SelectionEntry): void {
  const portalId = nearPortalId(entry.representativeId);
  if (portalId === null) return;
  commandPortal(entry.representativeId, portalId);
}
</script>

<template>
  <div v-if="selection.length > 0" class="selection-panel">
    <div
      v-for="entry in selection"
      :key="entry.typeName"
      class="panel-entry"
    >
      <button
        type="button"
        class="entry-shrink"
        :title="isShrunk(entry.typeName) ? t('oc.game.panel.expand') : t('oc.game.panel.shrink')"
        @click="toggleShrink(entry.typeName)"
      >
        <i :class="isShrunk(entry.typeName) ? 'fa-solid fa-plus' : 'fa-solid fa-minus'"></i>
      </button>

      <!-- 条目头：类型名 / 血量护盾 / 订单状态 -->
      <p class="entry-header">
        <span class="entry-type">{{ displayNameOfType(entry.typeName) }}</span>
        <span v-if="entry.count > 1" class="entry-count">×{{ entry.count }}</span>
        <span class="entry-hp">
          <i class="fa-solid fa-heart entry-icon"></i>
          {{ (entities.get(entry.representativeId) ?? buildings.get(entry.representativeId))?.health ?? "-" }}
        </span>
        <span class="entry-hp">
          <i class="fa-solid fa-shield-halved entry-icon"></i>
          {{ (entities.get(entry.representativeId) ?? buildings.get(entry.representativeId))?.shield ?? "-" }}
        </span>
        <span class="entry-order">
          {{ t("oc.game.panel.order") }}: {{ orderLabel(entry.representativeId) }}
        </span>
      </p>

      <!-- 订单队列控制：建造/生产/训练运行或暂停时出现（暂停/恢复/取消全部） -->
      <div
        v-if="orderControlsVisible(entry.representativeId)"
        class="entry-order-controls"
      >
        <button
          type="button"
          class="entry-button"
          @click="orderPaused(entry.representativeId)
            ? commandResumeOrders(entry.representativeId)
            : commandPauseOrders(entry.representativeId)"
        >
          {{ orderPaused(entry.representativeId)
            ? t("oc.game.panel.resumeOrders")
            : t("oc.game.panel.pauseOrders") }}
        </button>
        <button
          type="button"
          class="entry-button entry-button-danger"
          @click="commandCancelOrders(entry.representativeId)"
        >
          {{ t("oc.game.panel.cancelOrders") }}
        </button>
      </div>

      <template v-if="!isShrunk(entry.typeName)">
        <!-- Factory（实体）：详情 + 生产 / 训练 -->
        <div
          v-if="!entry.isBuilding && factoryInfo(entry.typeName, entry.representativeId) !== null"
          class="entry-section"
        >
          <p class="entry-caption">{{ t("oc.game.panel.factory") }}</p>
          <p class="entry-kv">
            batchSize: {{ factoryInfo(entry.typeName, entry.representativeId)?.batchSize ?? "-" }}
            · speedMultiplier: {{ factoryInfo(entry.typeName, entry.representativeId)?.speedMultiplier ?? "-" }}
          </p>
          <div class="entry-row">
            <RecipePicker
              category="produce"
              kind="item"
              @pick="produceRecipe[entry.typeName] = $event"
            />
            <input
              class="entry-amount"
              :value="amountOf(entry)"
              @input="setAmount(entry, ($event.target as HTMLInputElement).value)"
            />
            <button
              type="button"
              class="entry-button"
              :disabled="produceRecipe[entry.typeName] === undefined"
              @click="onProduce(entry, produceRecipe[entry.typeName] ?? null)"
            >
              {{ t("oc.game.panel.produce") }}
            </button>
          </div>
          <div class="entry-row">
            <RecipePicker
              category="train"
              kind="entity"
              @pick="trainRecipe[entry.typeName] = $event"
            />
            <button
              type="button"
              class="entry-button"
              :disabled="trainRecipe[entry.typeName] === undefined"
              @click="onTrain(entry, trainRecipe[entry.typeName] ?? null)"
            >
              {{ t("oc.game.panel.train") }}
            </button>
          </div>
        </div>

        <!-- Factory（建筑）：建筑行工厂详情 + 生产 / 训练（componentId = factory.id，命令层从 buildings 表解析） -->
        <div
          v-if="entry.isBuilding && buildingFactoryOf(entry.representativeId) !== null"
          class="entry-section"
        >
          <p class="entry-caption">{{ t("oc.game.panel.factory") }}</p>
          <p class="entry-kv">
            batchSize: {{ buildingFactoryOf(entry.representativeId)?.batchSize ?? "-" }}
            · speedMultiplier: {{ buildingFactoryOf(entry.representativeId)?.speedMultiplier ?? "-" }}
          </p>
          <div class="entry-row">
            <RecipePicker
              category="produce"
              kind="item"
              @pick="produceRecipe[entry.typeName] = $event"
            />
            <input
              class="entry-amount"
              :value="amountOf(entry)"
              @input="setAmount(entry, ($event.target as HTMLInputElement).value)"
            />
            <button
              type="button"
              class="entry-button"
              :disabled="produceRecipe[entry.typeName] === undefined"
              @click="onProduce(entry, produceRecipe[entry.typeName] ?? null)"
            >
              {{ t("oc.game.panel.produce") }}
            </button>
          </div>
          <div class="entry-row">
            <RecipePicker
              category="train"
              kind="entity"
              @pick="trainRecipe[entry.typeName] = $event"
            />
            <button
              type="button"
              class="entry-button"
              :disabled="trainRecipe[entry.typeName] === undefined"
              @click="onTrain(entry, trainRecipe[entry.typeName] ?? null)"
            >
              {{ t("oc.game.panel.train") }}
            </button>
          </div>
        </div>

        <!-- Carrier：载货聚合 + 卸下 -->
        <div v-if="cargoOf(entry.representativeId).length > 0" class="entry-section">
          <p class="entry-caption">{{ t("oc.game.panel.carrier") }}</p>
          <p
            v-for="cargo in cargoOf(entry.representativeId)"
            :key="cargo.typeName"
            class="entry-kv"
          >
            {{ displayNameOfItem(cargo.typeName) }} ×{{ cargo.count }}
          </p>
          <button
            type="button"
            class="entry-button"
            @click="commandUnload(entry.representativeId)"
          >
            {{ t("oc.game.panel.unload") }}
          </button>
        </div>

        <!-- 进入传送门：单位站在门的 1.5 瓦内出现 -->
        <div
          v-if="nearPortalId(entry.representativeId) !== null"
          class="entry-section"
        >
          <button
            type="button"
            class="entry-button"
            @click="onEnterPortal(entry)"
          >
            {{ t("oc.game.panel.enterPortal") }}
          </button>
        </div>

        <!-- Inventory：物品条目（实体读详情镜像 / 建筑读建筑行详情，拖拽到画布单位 = TRANSFER） -->
        <div
          v-for="inventory in inventoriesOf(entry)"
          :key="inventory.id"
          class="entry-section"
        >
          <p class="entry-caption">{{ t("oc.game.panel.inventory") }} #{{ inventory.id }}</p>
          <p
            v-for="item in inventory.items ?? []"
            :key="item.name"
            class="entry-kv entry-item"
            draggable="true"
            :title="t('oc.game.panel.transferHint')"
            @dragstart="onDragStart(entry, item, $event, inventory.id)"
            @dragend="pendingTransfer = null"
          >
            <!-- iconUrl 下发时贴图标（draggable=false 防止图片拖拽劫持转移拖拽），否则 fa-icon 兜底 -->
            <img
              v-if="itemIconUrl(item.name) !== null"
              :src="itemIconUrl(item.name) ?? ''"
              class="entry-item-img"
              alt=""
              draggable="false"
            />
            <i v-else class="fa-solid fa-up-right-from-square entry-icon"></i>
            {{ displayNameOfItem(item.name) }} ×{{ item.amount }}
          </p>
          <p
            v-if="(inventory.items ?? []).length === 0"
            class="entry-kv entry-kv-dim"
          >
            {{ t("oc.game.panel.inventoryEmpty") }}
          </p>
        </div>

        <!-- 建造：有建造臂（builder 组件）的实体条目显示建造放置 -->
        <div
          v-if="!entry.isBuilding && (entities.get(entry.representativeId)?.builder ?? null) !== null"
          class="entry-section"
        >
          <p class="entry-caption">{{ t("oc.game.panel.building") }}</p>
          <div class="entry-row">
            <RecipePicker
              category="build"
              kind="building"
              @pick="startBuild($event)"
            />
          </div>
        </div>

        <!-- Building：占地信息（建筑条目） -->
        <div v-if="entry.isBuilding" class="entry-section">
          <p class="entry-caption">{{ t("oc.game.panel.building") }}</p>
          <p class="entry-kv">
            {{ buildings.get(entry.representativeId)?.width }}×{{ buildings.get(entry.representativeId)?.height }}
          </p>
        </div>
      </template>

      <p v-if="entry.count > 1 && !isShrunk(entry.typeName)" class="entry-batch-note">
        {{ t("oc.game.panel.batchNote", { count: entry.count }) }}
      </p>
    </div>
  </div>
</template>

<style scoped>
/* 整条右移让开左下角（工具按钮组 + 定位按钮），玩家单位不被条目盖住 */
.selection-panel {
  position: absolute;
  left: 220px;
  bottom: 24px;
  right: 200px;
  z-index: 22;
  display: flex;
  gap: 8px;
  align-items: flex-end;
  overflow-x: auto;
  pointer-events: none;
}

.panel-entry {
  position: relative;
  min-width: 230px;
  max-width: 280px;
  padding: 8px 10px 8px 26px;
  border: 1px solid var(--oc-border);
  border-radius: 10px;
  background-color: rgb(26 26 26 / 92%);
  box-shadow: var(--oc-shadow-1);
  pointer-events: auto;
}

.entry-shrink {
  position: absolute;
  top: 6px;
  left: 6px;
  width: 16px;
  height: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: 1px solid var(--oc-border);
  border-radius: 4px;
  background: transparent;
  color: var(--oc-text-dim);
  font-size: 9px;
  cursor: pointer;
}

.entry-shrink:hover {
  color: var(--oc-accent);
  border-color: var(--oc-accent);
}

.entry-header {
  margin: 0 0 4px;
  display: flex;
  flex-wrap: wrap;
  gap: 4px 10px;
  align-items: baseline;
  font-size: 12px;
}

.entry-type {
  font-weight: bold;
  color: var(--oc-accent);
}

.entry-count {
  color: var(--oc-text-dim);
}

.entry-hp {
  color: var(--oc-text);
}

.entry-icon {
  color: var(--oc-text-dim);
  font-size: 10px;
  margin-right: 2px;
}

.entry-item-img {
  width: 12px;
  height: 12px;
  margin-right: 2px;
  vertical-align: -2px;
}

.entry-order {
  color: var(--oc-warn-text);
  font-size: 11px;
}

.entry-section {
  margin-top: 6px;
  padding-top: 6px;
  border-top: 1px solid var(--oc-hairline);
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.entry-caption {
  margin: 0;
  font-size: 11px;
  color: var(--oc-text-dim);
  text-transform: uppercase;
  letter-spacing: 0.5px;
}

.entry-kv {
  margin: 0;
  font-size: 12px;
}

.entry-kv-dim {
  color: var(--oc-text-dim);
}

.entry-item {
  cursor: grab;
  color: var(--oc-text);
}

.entry-item:active {
  cursor: grabbing;
}

.entry-row {
  display: flex;
  gap: 6px;
  align-items: center;
}

.entry-row > :first-child {
  flex: 1;
}

.entry-amount {
  width: 56px;
  height: 28px;
  font-size: 12px;
  flex-shrink: 0;
}

.entry-button {
  padding: 5px 10px;
  border: 1px solid var(--oc-accent);
  border-radius: 6px;
  background: transparent;
  color: var(--oc-accent);
  font-family: inherit;
  font-size: 12px;
  cursor: pointer;
  white-space: nowrap;
  flex-shrink: 0;
}

.entry-button:hover:enabled {
  background-color: var(--oc-accent-soft);
}

.entry-order-controls {
  display: flex;
  gap: 6px;
  margin: 6px 0;
}

.entry-button-danger {
  color: var(--oc-warn-text);
}

.entry-button:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.entry-batch-note {
  margin: 6px 0 0;
  font-size: 11px;
  color: var(--oc-text-dim);
}
</style>
