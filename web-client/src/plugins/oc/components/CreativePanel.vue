<script setup lang="ts">
import { computed, reactive, ref } from "vue";
import { useI18n } from "vue-i18n";
import { postCreativeGive } from "../api/oc";
import { showError, showInfo } from "../errors";
import {
  capsOf,
  displayNameOf,
  entriesOf,
  hasFailed,
  itemCapsOf,
} from "../game/registry";
import { resolveTextureUrl } from "../game/textures";
import {
  CREATIVE_SPAWN_EXCLUDED,
  creativeEnabled,
  enterCreativePlacing,
} from "../game/creative";
import { uiVersion } from "../game/state";

/**
 * 创造模式面板（左下角工具组第 V 键 / 「创造模式」按钮开关）：头部只读状态显示 +
 * 三个「搜索栏 + 结果列表 + 行按钮」分区——
 * - 获得物品：item 注册表 + 共享数量输入（默认 64，自然数），行内「获得」→ give，
 *   响应的背包最终总量回显在行状态文本；
 * - 建造建筑：building 注册表，行内「放置」→ 进入创造放置模式（面板关闭，光标带
 *   ghost，左键落成可连续放置，右键/Esc 取消）；
 * - 训练单位：entity 注册表（排除玩家/创造体化身）+ 共享数量输入（1~64），行内
 *   「生成」→ 进入创造放置模式。
 * 模式开关不在客户端（管理员改数据 + 重进世界生效）：头部只显示当前状态与开启方式提示；
 * 未开启时三个分区保持可见但禁用。面板内键盘输入经 onPanelKeydown 阻断冒泡，
 * 不漏进全局热键（WASD/J/B/V/F3）。
 */
const { t } = useI18n();

const emit = defineEmits<{ close: [] }>();

/* ---------- 面板内按键阻断：焦点在面板里时按键不进全局热键；Esc 关面板 ---------- */
function onPanelKeydown(event: KeyboardEvent): void {
  event.stopPropagation();
  if (event.key === "Escape") emit("close");
}

/* ---------- 注册表条目投影（注册表 Map 非响应式：void uiVersion 驱动列表重算） ---------- */
interface CreativeEntry {
  name: string;
  label: string;
  /** 建筑占地提示（缺席 = ""，不显示）；item/entity 不显示 */
  size: string;
}

const items = computed<CreativeEntry[]>(() => {
  void uiVersion.value;
  return entriesOf("item").map((entry) => ({
    name: entry.name,
    label: displayNameOf(entry),
    size: "",
  }));
});

const buildings = computed<CreativeEntry[]>(() => {
  void uiVersion.value;
  return entriesOf("building").map((entry) => {
    const footprint = capsOf(entry).footprint;
    return {
      name: entry.name,
      label: displayNameOf(entry),
      size: footprint === undefined ? "" : `${footprint.width}×${footprint.height}`,
    };
  });
});

const units = computed<CreativeEntry[]>(() => {
  void uiVersion.value;
  return entriesOf("entity")
    .filter((entry) => !CREATIVE_SPAWN_EXCLUDED.has(entry.name))
    .map((entry) => ({
      name: entry.name,
      label: displayNameOf(entry),
      size: "",
    }));
});

/** 搜索过滤：显示名与注册键都不区分大小写地包含 */
function byQuery(list: CreativeEntry[], query: string): CreativeEntry[] {
  const q = query.trim().toLowerCase();
  if (q === "") return list;
  return list.filter(
    (entry) => entry.label.toLowerCase().includes(q) || entry.name.toLowerCase().includes(q),
  );
}

const itemSearch = ref("");
const buildSearch = ref("");
const spawnSearch = ref("");
const filteredItems = computed(() => byQuery(items.value, itemSearch.value));
const filteredBuildings = computed(() => byQuery(buildings.value, buildSearch.value));
const filteredUnits = computed(() => byQuery(units.value, spawnSearch.value));

/* ---------- 获得物品 ---------- */
/** 共享数量输入（自然数字符串；点击「获得」时校验） */
const giveAmount = ref("64");
/** 行内状态：物品名 → 最近一次 give 的背包最终总量文本 */
const giveStatus = reactive<Record<string, string>>({});
/** 行内请求在途：物品名 → true（按钮转禁用，防双击重复入包） */
const giveBusy = reactive<Record<string, boolean>>({});

/** 自然数解析：非正/非整数返回 null，upper 有界（生成数量钳 64） */
function parseNatural(raw: string, upper: number): number | null {
  const value = Number(raw);
  if (!Number.isInteger(value) || value < 1) return null;
  return Math.min(value, upper);
}

async function onGive(name: string): Promise<void> {
  const amount = parseNatural(giveAmount.value, Number.MAX_SAFE_INTEGER);
  if (amount === null) {
    showInfo(t("oc.game.creative.amountInvalid"));
    return;
  }
  giveBusy[name] = true;
  try {
    const result = await postCreativeGive(name, String(amount));
    giveStatus[name] = t("oc.game.creative.giveOk", { amount: result.amount });
  } catch (error) {
    showError(error); // 400「creative mode is off」等服务器原因透出
  } finally {
    giveBusy[name] = false;
  }
}

/** 物品图标完整 URL（item 条目带 iconUrl 时经请求层解析；否则 null → fa-icon 兜底） */
function iconUrlOf(name: string): string | null {
  const iconUrl = itemCapsOf(name).iconUrl;
  return iconUrl === undefined ? null : resolveTextureUrl(iconUrl);
}

/* ---------- 建造 / 生成：进入创造放置模式并关面板 ---------- */
const spawnCount = ref("1");

function onPlaceBuilding(name: string): void {
  enterCreativePlacing("building", name, 1);
  emit("close");
}

function onSpawnUnit(name: string): void {
  const count = parseNatural(spawnCount.value, 64);
  if (count === null) {
    showInfo(t("oc.game.creative.amountInvalid"));
    return;
  }
  enterCreativePlacing("unit", name, count);
  emit("close");
}
</script>

<template>
  <div class="creative-panel" @mousedown.stop @keydown="onPanelKeydown">
    <!-- 头部：标题 + 只读状态（开关在服务端数据侧，客户端不提供切换） -->
    <div class="creative-head">
      <span class="creative-title">
        <i class="fa-solid fa-wand-magic-sparkles"></i>
        {{ t("oc.game.creative.title") }}
      </span>
      <span class="creative-state" :class="{ 'creative-state-on': creativeEnabled }">
        {{
          creativeEnabled
            ? t("oc.game.creative.stateOn")
            : t("oc.game.creative.stateOff")
        }}
      </span>
    </div>
    <p class="creative-hint">{{ t("oc.game.creative.hint") }}</p>

    <!-- 未开启时三分区禁用 + 一行提示（开关保持可用） -->
    <p v-if="!creativeEnabled" class="creative-note">
      {{ t("oc.game.creative.needEnable") }}
    </p>

    <!-- 分区一：获得物品 -->
    <section class="creative-section" :class="{ 'creative-section-off': !creativeEnabled }">
      <p class="creative-caption">{{ t("oc.game.creative.giveTitle") }}</p>
      <div class="creative-controls">
        <input
          v-model="itemSearch"
          class="creative-search"
          :placeholder="t('oc.game.tools.search')"
          :disabled="!creativeEnabled"
        />
        <input
          v-model="giveAmount"
          class="creative-count"
          inputmode="numeric"
          :title="t('oc.game.creative.giveAmountLabel')"
          :disabled="!creativeEnabled"
        />
      </div>
      <div class="creative-rows">
        <div v-for="entry in filteredItems" :key="entry.name" class="creative-row">
          <img
            v-if="iconUrlOf(entry.name) !== null"
            :src="iconUrlOf(entry.name) ?? ''"
            class="creative-thumb"
            alt=""
            draggable="false"
          />
          <i v-else class="fa-solid fa-cube creative-thumb-icon"></i>
          <span class="creative-name" :title="entry.name">{{ entry.label }}</span>
          <span v-if="giveStatus[entry.name]" class="creative-status">{{ giveStatus[entry.name] }}</span>
          <button
            type="button"
            class="creative-action"
            :disabled="!creativeEnabled || giveBusy[entry.name] === true"
            @click="void onGive(entry.name)"
          >
            {{ t("oc.game.creative.giveAction") }}
          </button>
        </div>
        <p v-if="hasFailed('item')" class="creative-empty">
          {{ t("oc.game.tools.registryFailed") }}
        </p>
        <p v-else-if="filteredItems.length === 0" class="creative-empty">
          {{ t("oc.game.tools.noResults") }}
        </p>
      </div>
    </section>

    <!-- 分区二：建造建筑（放置 → 创造放置模式） -->
    <section class="creative-section" :class="{ 'creative-section-off': !creativeEnabled }">
      <p class="creative-caption">{{ t("oc.game.creative.buildTitle") }}</p>
      <div class="creative-controls">
        <input
          v-model="buildSearch"
          class="creative-search"
          :placeholder="t('oc.game.tools.search')"
          :disabled="!creativeEnabled"
        />
      </div>
      <div class="creative-rows">
        <div v-for="entry in filteredBuildings" :key="entry.name" class="creative-row">
          <i class="fa-solid fa-warehouse creative-thumb-icon"></i>
          <span class="creative-name" :title="entry.name">{{ entry.label }}</span>
          <span v-if="entry.size !== ''" class="creative-size">{{ entry.size }}</span>
          <button
            type="button"
            class="creative-action"
            :disabled="!creativeEnabled"
            @click="onPlaceBuilding(entry.name)"
          >
            {{ t("oc.game.creative.buildAction") }}
          </button>
        </div>
        <p v-if="hasFailed('building')" class="creative-empty">
          {{ t("oc.game.tools.registryFailed") }}
        </p>
        <p v-else-if="filteredBuildings.length === 0" class="creative-empty">
          {{ t("oc.game.tools.noResults") }}
        </p>
      </div>
    </section>

    <!-- 分区三：训练单位（生成 → 创造放置模式；排除玩家/创造体化身） -->
    <section class="creative-section" :class="{ 'creative-section-off': !creativeEnabled }">
      <p class="creative-caption">{{ t("oc.game.creative.spawnTitle") }}</p>
      <div class="creative-controls">
        <input
          v-model="spawnSearch"
          class="creative-search"
          :placeholder="t('oc.game.tools.search')"
          :disabled="!creativeEnabled"
        />
        <input
          v-model="spawnCount"
          class="creative-count"
          inputmode="numeric"
          :title="t('oc.game.creative.spawnCountLabel')"
          :disabled="!creativeEnabled"
        />
      </div>
      <div class="creative-rows">
        <div v-for="entry in filteredUnits" :key="entry.name" class="creative-row">
          <i class="fa-solid fa-helmet-safety creative-thumb-icon"></i>
          <span class="creative-name" :title="entry.name">{{ entry.label }}</span>
          <button
            type="button"
            class="creative-action"
            :disabled="!creativeEnabled"
            @click="onSpawnUnit(entry.name)"
          >
            {{ t("oc.game.creative.spawnAction") }}
          </button>
        </div>
        <p v-if="hasFailed('entity')" class="creative-empty">
          {{ t("oc.game.tools.registryFailed") }}
        </p>
        <p v-else-if="filteredUnits.length === 0" class="creative-empty">
          {{ t("oc.game.tools.noResults") }}
        </p>
      </div>
    </section>
  </div>
</template>

<style scoped>
/* 与 tools-panel 同族观感：左侧浮起、更深底色、随内容纵向滚动（抬高让开四颗工具按钮） */
.creative-panel {
  position: absolute;
  left: 0;
  bottom: 216px;
  z-index: 24;
  width: 340px;
  max-height: 62vh;
  display: flex;
  flex-direction: column;
  padding: 10px;
  border: 1px solid var(--oc-border);
  border-radius: 10px;
  background-color: rgb(26 26 26 / 96%);
  box-shadow: var(--oc-shadow-1);
  overflow-y: auto;
}

.creative-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.creative-title {
  font-size: 13px;
  color: var(--oc-accent);
}

.creative-title i {
  margin-right: 4px;
}

.creative-state {
  padding: 3px 10px;
  border: 1px solid var(--oc-border);
  border-radius: 999px;
  color: var(--oc-text-dim);
  font-size: 11px;
  flex-shrink: 0;
}

.creative-state-on {
  border-color: var(--oc-accent);
  background-color: var(--oc-accent-soft);
  color: var(--oc-accent);
}

.creative-hint {
  margin: 6px 0 0;
  color: var(--oc-text-dim);
  font-size: 11px;
  line-height: 1.5;
}

.creative-note {
  margin: 6px 0 0;
  padding: 4px 8px;
  border: 1px solid var(--oc-warn-text);
  border-radius: 6px;
  color: var(--oc-warn-text);
  font-size: 12px;
}

.creative-section {
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--oc-hairline);
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.creative-section-off {
  opacity: 0.55;
}

.creative-caption {
  margin: 0;
  font-size: 11px;
  color: var(--oc-text-dim);
  text-transform: uppercase;
  letter-spacing: 0.5px;
}

.creative-controls {
  display: flex;
  gap: 6px;
}

.creative-search {
  flex: 1;
  min-width: 0;
  height: 28px;
  font-size: 12px;
}

.creative-count {
  width: 52px;
  height: 28px;
  font-size: 12px;
  flex-shrink: 0;
}

.creative-rows {
  display: flex;
  flex-direction: column;
  gap: 2px;
  max-height: 180px;
  overflow-y: auto;
}

.creative-row {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px 6px;
  border-radius: 6px;
}

.creative-row:hover {
  background-color: var(--oc-accent-soft);
}

.creative-thumb {
  width: 16px;
  height: 16px;
  flex-shrink: 0;
  image-rendering: pixelated;
}

.creative-thumb-icon {
  width: 16px;
  flex-shrink: 0;
  color: var(--oc-text-dim);
  font-size: 12px;
  text-align: center;
}

.creative-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
}

.creative-size {
  color: var(--oc-text-dim);
  font-size: 11px;
  flex-shrink: 0;
}

.creative-status {
  color: var(--oc-accent);
  font-size: 11px;
  flex-shrink: 0;
}

.creative-action {
  padding: 3px 10px;
  border: 1px solid var(--oc-accent);
  border-radius: 6px;
  background: transparent;
  color: var(--oc-accent);
  font-family: inherit;
  font-size: 11px;
  cursor: pointer;
  white-space: nowrap;
  flex-shrink: 0;
}

.creative-action:hover:enabled {
  background-color: var(--oc-accent-soft);
}

.creative-action:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}

.creative-empty {
  margin: 4px 0 0;
  color: var(--oc-text-dim);
  font-size: 12px;
}
</style>
