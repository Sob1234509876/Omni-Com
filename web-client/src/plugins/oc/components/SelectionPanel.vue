<script setup lang="ts">
import { computed, reactive, ref } from "vue";
import { useI18n } from "vue-i18n";
import RecipePicker from "./RecipePicker.vue";
import {
  commandPauseOrders,
  commandResumeOrders,
  commandCancelOrders,
} from "../game/commands";
import type { OcCarrierDetail, OcFactoryDetail, OcInventoryDetail, OcOrderSnapshot } from "../api/types";
import {
  bootstrap,
  buildPlacing,
  componentOrderSnapshots,
  entityDetails,
  orderSnapshots,
  pendingTransfer,
  portals,
  selectedIds,
  uiVersion,
  entities,
  buildings,
} from "../game/state";
import { capsOfType, displayNameOfItem, displayNameOfKey, displayNameOfType, itemCapsOf, recipesFor } from "../game/registry";
import { resolveTextureUrl } from "../game/textures";
import {
  commandBoard,
  commandDebark,
  commandPortal,
  commandProduce,
  commandTrain,
} from "../game/commands";
import { PANEL_SHRINK_PREFIX } from "../game/constants";
import { followId, toggleFollow } from "../game/follow";

/**
 * 底部选择面板：每个选中的类型一条目（多选同型只渲染代表性单位详情，命令对
 * 全部可执行者逐个发送）。条目内容按实时实例详情 / 类型能力提示渲染：
 * Factory → 生产/训练；Carrier → 容量条 + 载员 + 登车/出舱；Inventory → 物品（可拖拽到画布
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
  /** 已放置的传送门（独立世界对象：不在实体/建筑表，不可命令） */
  isPortal: boolean;
}

const selection = computed<SelectionEntry[]>(() => {
  void uiVersion.value;
  const seen = new Map<string, SelectionEntry>();
  for (const id of selectedIds.value) {
    // 三类选中对象：实体 → 建筑 → 已放置的传送门（都带 typeName，按类型聚合成条目）
    const live = entities.get(id) ?? buildings.get(id) ?? portals.get(id);
    if (live === undefined) continue;
    const existing = seen.get(live.typeName);
    if (existing === undefined) {
      seen.set(live.typeName, {
        typeName: live.typeName,
        representativeId: id,
        count: 1,
        isBuilding: buildings.has(id),
        isPortal: portals.has(id),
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

/** 视角跟随：只跟实体条目（建筑/传送门不动）；跟随条目的代表单位（多选同型时跟第一个） */
function toggleFollowEntry(entry: SelectionEntry): void {
  if (entry.isBuilding || entry.isPortal) return;
  toggleFollow(entry.representativeId);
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

/**
 * 条目工厂组件的实例 id（PRODUCE/TRAIN 的 componentId 槽位）：建筑条目读建筑行工厂详情，
 * 实体条目读实体行/详情镜像。此前两路都只走实体详情——建筑条目在注册表没带 factory.id
 * 时拿不到 id，点「生产/训练」静默无反应。
 */
function factoryComponentIdOf(entry: SelectionEntry): number | undefined {
  if (entry.isBuilding) return buildings.get(entry.representativeId)?.factory?.id;
  return (
    entities.get(entry.representativeId)?.factory?.id ??
    entityDetails.get(entry.representativeId)?.factory?.id ??
    factoryInfo(entry.typeName, entry.representativeId)?.id
  );
}

/**
 * 该条目工厂组件的类型注册名（决定它实际能执行哪些配方）：实体读工厂详情槽位，建筑读建筑行
 * 工厂详情（回退类型槽位）。拿不到返回 null（旧服务端不带 typeName：不按使用者过滤）。
 */
function factoryTypeOf(entry: SelectionEntry): string | null {
  const factory = entry.isBuilding
    ? (buildingFactoryOf(entry.representativeId) ?? factoryInfo(entry.typeName, entry.representativeId))
    : factoryInfo(entry.typeName, entry.representativeId);
  return factory?.typeName ?? null;
}

/** 该条目工厂是否真的有可执行的某类配方：没有就不显示对应的生产/训练操作区 */
function hasRecipes(entry: SelectionEntry, category: "produce" | "train"): boolean {
  return recipesFor(category, factoryTypeOf(entry)).length > 0;
}

function onProduce(entry: SelectionEntry, recipeName: string | null): void {
  if (recipeName === null) return;
  const factoryId = factoryComponentIdOf(entry);
  if (factoryId === undefined) return;
  commandProduce(entry.representativeId, factoryId, recipeName, amountOf(entry) || "1");
}

function onTrain(entry: SelectionEntry, recipeName: string | null): void {
  if (recipeName === null) return;
  const factoryId = factoryComponentIdOf(entry);
  if (factoryId === undefined) return;
  commandTrain(entry.representativeId, factoryId, recipeName);
}

/* ---------- 载员 / 容量条 / 登车 / 出舱 ---------- */
/** 条目的 carrier 列表（实体行优先，详情镜像兜底）；无 carrier 的条目 = [] */
function carriersOf(representativeId: number): OcCarrierDetail[] {
  return (
    entities.get(representativeId)?.carriers ??
    entityDetails.get(representativeId)?.carriers ??
    []
  );
}

/** 容量条填充宽度（usedSpace / maxSize 的百分比；上限缺失/非法按 0% 处理） */
function carrierFillPercent(carrier: OcCarrierDetail): string {
  const max = Number(carrier.maxSize);
  const used = Number(carrier.usedSpace);
  if (!Number.isFinite(max) || max <= 0 || !Number.isFinite(used)) return "0%";
  return `${Math.min(100, Math.max(0, (used / max) * 100))}%`;
}

/** 容量条文案：已占 / 上限（如「载员占用：50 / 100」）；旧服务端缺字段时用 - 兜底 */
function carrierLoadText(carrier: OcCarrierDetail): string {
  return t("oc.game.panel.carrierLoad", {
    used: carrier.usedSpace ?? "-",
    max: carrier.maxSize ?? "-",
  });
}

/** 载具条目下可登车的选中实体数：选中集里的其他实体。注意排除的是载具的实体 id
 *  （representativeId），不是 carrier 组件 id——否则载具自己也会被算进乘员。 */
function boardCountOf(representativeId: number): number {
  if (carriersOf(representativeId).length === 0) return 0;
  return selectedIds.value.filter((id) => id !== representativeId && entities.has(id)).length;
}

function onBoard(representativeId: number, carrierId: number): void {
  commandBoard(carrierId, representativeId);
}

function onDebark(carrierId: number): void {
  commandDebark(carrierId);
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

function orderLabel(snapshot: OcOrderSnapshot | null): string {
  const parts: string[] = [];
  const type = snapshot?.current?.type;
  if (type !== undefined) {
    const key = ORDER_TYPE_KEYS[type];
    parts.push(key === undefined ? type : t(key));
  }
  parts.push(t(`oc.game.orderState.${snapshot?.state ?? "none"}`));
  if (snapshot != null && snapshot.current !== null && snapshot.state === "running") {
    parts.push(`${Math.round(snapshot.fraction * 100)}%`);
  }
  const pendingCount = snapshot?.pending.length ?? 0;
  if (pendingCount > 0) parts.push(t("oc.game.orderState.queueCount", { count: pendingCount }));
  return parts.join(" · ");
}

/* ---------- 订单队列控制（暂停/恢复/取消全部） ---------- */
/** 建造/生产/训练三类订单的运行或暂停态才显示控制组 */
const PRODUCTION_ORDER_TYPES = new Set(["build", "produce", "train"]);

/** 条目的订单视图：snapshot = 面板显示的队列；controlTargetId = 暂停/恢复/取消命令的 entityId
 *  （null = 无法寻址宿主，只显示进度不出按钮） */
interface OrderView {
  snapshot: OcOrderSnapshot | null;
  /** 队列宿主（实体或建筑 id）：暂停/恢复/取消命令的 entityId 槽位 */
  controlTargetId: number | null;
  /**
   * 组件队列的 componentId 槽位（工厂帧 hostId = 工厂组件 id；建造臂帧 hostId = 实体宿主的
   * 实体 id 或建筑宿主的建造臂组件 id）：带 componentId 时服务端按「宿主 + 组件」寻址，建筑宿主
   * 不带 componentId 会被 400 拒绝（「a building host has no queue of its own」）。
   */
  controlComponentId: number | null;
}

/**
 * 条目 → 订单视图。一个单位身上可能挂着三条互不相干的队列，各有各的帧 hostId：
 * - 实体自身队列（move 等）：orderSnapshots[实体 id]（REST 快照 + hostKind=entity 帧）；
 * - 建造臂队列（实体宿主，hostKind=builder，hostId = 宿主实体 id）：componentOrderSnapshots[实体 id]；
 * - 工厂队列（hostKind=factory，hostId = 工厂组件 id）：componentOrderSnapshots[factory.id]。
 * 施工中的建筑自己没有队列：建造订单挂在建造者上，按施工点（footprint 中心）对上那条
 * builder 快照来显示进度；控制命令发给建造者实体（建筑宿主的建造臂帧 hostId 是组件 id，
 * 寻址不到宿主，只显示进度不出按钮）。传送门没有队列。
 */
function orderView(entry: SelectionEntry): OrderView {
  void uiVersion.value; // 快照 Map 非响应式：依赖 uiVersion bump 触发重算
  if (entry.isPortal) return { snapshot: null, controlTargetId: null, controlComponentId: null };
  const rep = entry.representativeId;
  const building = entry.isBuilding ? buildings.get(rep) : undefined;
  if (building !== undefined && building.isBuilding) {
    const cx = building.x + building.width / 2;
    const cy = building.y + building.height / 2;
    for (const [hostId, snapshot] of componentOrderSnapshots) {
      const current = snapshot.current;
      if (
        current === null ||
        current.type !== "build" ||
        current.destinationX === undefined ||
        current.destinationY === undefined
      ) {
        continue;
      }
      if (Math.hypot(current.destinationX - cx, current.destinationY - cy) > 0.5) continue;
      if (entities.has(hostId)) {
        // 实体宿主的建造臂：帧 hostId = 宿主实体 id，组件 = 该实体的建造臂
        return { snapshot, controlTargetId: hostId,
          controlComponentId: entities.get(hostId)?.builder?.id ?? null };
      }
      // 建筑宿主的建造臂：帧 hostId = 建造臂组件 id，宿主 = 这栋施工中的建筑
      return { snapshot, controlTargetId: rep, controlComponentId: hostId };
    }
    return { snapshot: null, controlTargetId: null, controlComponentId: null };
  }
  // 有活儿的那条队列优先：建造臂 → 工厂 → 实体自身
  if (!entry.isBuilding) {
    const built = componentOrderSnapshots.get(rep);
    if (built !== undefined && built.current !== null) {
      return { snapshot: built, controlTargetId: rep,
        controlComponentId: entities.get(rep)?.builder?.id ?? null };
    }
  }
  const factoryId = factoryComponentIdOf(entry);
  const produced = factoryId === undefined ? undefined : componentOrderSnapshots.get(factoryId);
  if (produced !== undefined && produced.current !== null) {
    return { snapshot: produced, controlTargetId: rep, controlComponentId: factoryId ?? null };
  }
  return { snapshot: orderSnapshots.get(rep) ?? null, controlTargetId: rep, controlComponentId: null };
}

function orderControlsVisible(view: OrderView): boolean {
  if (view.controlTargetId === null || view.snapshot === null || view.snapshot.current === null) {
    return false;
  }
  return PRODUCTION_ORDER_TYPES.has(view.snapshot.current.type);
}

function orderPaused(view: OrderView): boolean {
  return view.snapshot?.paused === true;
}

/** 暂停/恢复只对可寻址的宿主发（controlTargetId = null 时按钮不渲染，这里再兜一层） */
function toggleOrderPause(view: OrderView): void {
  if (view.controlTargetId === null) return;
  const componentId = view.controlComponentId ?? undefined;
  if (orderPaused(view)) commandResumeOrders(view.controlTargetId, componentId);
  else commandPauseOrders(view.controlTargetId, componentId);
}

function cancelOrders(view: OrderView): void {
  if (view.controlTargetId === null) return;
  commandCancelOrders(view.controlTargetId, view.controlComponentId ?? undefined);
}

/* ---------- 已放置传送门（面板只读） ---------- */
/** 目的地「维度名 (x, y)」；未配对 = 未配对文案 */
function portalDestination(representativeId: number): string {
  const portal = portals.get(representativeId);
  if (
    portal === undefined ||
    portal.destinationDimensionId === null ||
    portal.destinationX === null ||
    portal.destinationY === null
  ) {
    return t("oc.game.panel.portalUnpaired");
  }
  const dimensionName =
    bootstrap.value?.dimensions.find((dimension) => dimension.id === portal.destinationDimensionId)
      ?.name ?? String(portal.destinationDimensionId);
  return `${displayNameOfKey(dimensionName)} (${portal.destinationX}, ${portal.destinationY})`;
}

/** 当前流量 / 上限（十进制字符串原样；缺席 = -） */
function portalFlow(representativeId: number): string {
  const portal = portals.get(representativeId);
  if (portal === undefined) return "-";
  return `${portal.flow ?? "-"} / ${portal.maxFlow ?? "-"}`;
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
        <button
          v-if="!entry.isBuilding && !entry.isPortal"
          type="button"
          class="entry-follow"
          :class="{ 'entry-follow-active': followId === entry.representativeId }"
          :title="followId === entry.representativeId ? t('oc.game.follow.buttonActive') : t('oc.game.follow.button')"
          @click="toggleFollowEntry(entry)"
        >
          <i class="fa-solid fa-crosshairs"></i>
          {{ followId === entry.representativeId ? t("oc.game.follow.buttonActive") : t("oc.game.follow.button") }}
        </button>
        <span v-if="!entry.isPortal" class="entry-hp">
          <i class="fa-solid fa-heart entry-icon"></i>
          {{ (entities.get(entry.representativeId) ?? buildings.get(entry.representativeId))?.health ?? "-" }}
        </span>
        <span v-if="!entry.isPortal" class="entry-hp">
          <i class="fa-solid fa-shield-halved entry-icon"></i>
          {{ (entities.get(entry.representativeId) ?? buildings.get(entry.representativeId))?.shield ?? "-" }}
        </span>
        <span v-if="!entry.isPortal" class="entry-order">
          {{ t("oc.game.panel.order") }}: {{ orderLabel(orderView(entry).snapshot) }}
        </span>
      </p>

      <!-- 订单队列控制：建造/生产/训练运行或暂停时出现（暂停/恢复/取消全部） -->
      <div
        v-if="orderControlsVisible(orderView(entry))"
        class="entry-order-controls"
      >
        <button
          type="button"
          class="entry-button"
          @click="toggleOrderPause(orderView(entry))"
        >
          {{ orderPaused(orderView(entry))
            ? t("oc.game.panel.resumeOrders")
            : t("oc.game.panel.pauseOrders") }}
        </button>
        <button
          type="button"
          class="entry-button entry-button-danger"
          @click="cancelOrders(orderView(entry))"
        >
          {{ t("oc.game.panel.cancelOrders") }}
        </button>
      </div>

      <template v-if="!isShrunk(entry.typeName)">
        <!-- 已放置的传送门：目的地 + 流量（只读；门不可命令，进门用右键门或面板的进入按钮） -->
        <div v-if="entry.isPortal" class="entry-section">
          <p class="entry-kv">{{ t("oc.game.panel.portalDestination") }}: {{ portalDestination(entry.representativeId) }}</p>
          <p class="entry-kv">{{ t("oc.game.panel.portalFlow") }}: {{ portalFlow(entry.representativeId) }}</p>
          <p class="entry-kv entry-kv-dim">{{ t("oc.game.panel.portalNotCommandable") }}</p>
        </div>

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
          <div v-if="hasRecipes(entry, 'produce')" class="entry-row">
            <RecipePicker
              category="produce"
              kind="item"
              :factory-type="factoryTypeOf(entry)"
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
          <div v-if="hasRecipes(entry, 'train')" class="entry-row">
            <RecipePicker
              category="train"
              kind="entity"
              :factory-type="factoryTypeOf(entry)"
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
          <div v-if="hasRecipes(entry, 'produce')" class="entry-row">
            <RecipePicker
              category="produce"
              kind="item"
              :factory-type="factoryTypeOf(entry)"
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
          <div v-if="hasRecipes(entry, 'train')" class="entry-row">
            <RecipePicker
              category="train"
              kind="entity"
              :factory-type="factoryTypeOf(entry)"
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

        <!-- Carrier：每个 carrier 一根容量条 + 乘员/登车/出舱 -->
        <div
          v-for="carrier in carriersOf(entry.representativeId)"
          :key="carrier.id"
          class="entry-section"
        >
          <p class="entry-caption">{{ t("oc.game.panel.carrier") }} #{{ carrier.id }}</p>
          <!-- 空舱不画容量条（占用数字与“空载”提示仍在） -->
          <div
            v-if="carrier.cargo.length > 0"
            class="carrier-bar"
            :title="carrierLoadText(carrier)"
          >
            <div
              class="carrier-bar-fill"
              :style="{ width: carrierFillPercent(carrier) }"
            ></div>
          </div>
          <p class="entry-kv">{{ carrierLoadText(carrier) }}</p>
          <p
            v-for="cargo in carrier.cargo"
            :key="cargo.typeName"
            class="entry-kv"
          >
            {{ displayNameOfItem(cargo.typeName) }} ×{{ cargo.count }}
          </p>
          <p v-if="carrier.cargo.length === 0" class="entry-kv">
            {{ t("oc.game.panel.carrierEmpty") }}
          </p>
          <button
            v-if="carrier.cargo.length > 0"
            type="button"
            class="entry-button"
            @click="onDebark(carrier.id)"
          >
            {{ t("oc.game.panel.debark") }}
          </button>
          <button
            v-if="boardCountOf(entry.representativeId) > 0"
            type="button"
            class="entry-button"
            @click="onBoard(entry.representativeId, carrier.id)"
          >
            {{ t("oc.game.panel.board") }} ×{{ boardCountOf(entry.representativeId) }}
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

.entry-follow {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  margin-left: auto;
  padding: 1px 6px;
  border: 1px solid var(--oc-border);
  border-radius: 4px;
  background: transparent;
  color: var(--oc-text-dim);
  font-family: inherit;
  font-size: 10px;
  cursor: pointer;
}

.entry-follow:hover {
  color: var(--oc-accent);
  border-color: var(--oc-accent);
}

.entry-follow-active {
  color: var(--oc-accent);
  border-color: var(--oc-accent);
  background-color: var(--oc-accent-soft);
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

/* 载员容量条：底黑 + 青色填充（与画布上的单位容量条同色） */
.carrier-bar {
  height: 6px;
  border-radius: 3px;
  background: rgba(0, 0, 0, 0.45);
  border: 1px solid var(--oc-hairline);
  overflow: hidden;
}

.carrier-bar-fill {
  height: 100%;
  background: #2dd4bf;
  transition: width 0.15s linear;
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
