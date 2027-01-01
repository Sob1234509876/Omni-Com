<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from "vue";
import { useI18n } from "vue-i18n";
import CreativePanel from "./CreativePanel.vue";
import { stopFollow } from "../game/follow";
import { displayNameOf, entriesOf, ensureAll, hasFailed } from "../game/registry";
import {
  bootstrap,
  currentDimensionId,
  pendingCenter,
  switchDimension,
  uiVersion,
} from "../game/state";
import { subscribe } from "../composables/event-bus";

/**
 * 左下角工具按钮组（竖排）：维度切换（fa-layer-group）/ 图鉴（fa-book）/
 * 创造模式（fa-wand-magic-sparkles，V 键开关）/ 帮助（fa-circle-question）。
 * 各自弹出带搜索栏的面板；维度切换 = 换观看维度 + WS 重新 subscribe + 相机等
 * spawn 重新居中；图鉴 = item/entity/building 三个注册表条目（名字/描述/发现时间），
 * 搜索过滤名字与描述；创造面板（CreativePanel）含获得物品/建造建筑/训练单位三分区。
 */
const { t } = useI18n();

type PanelId = "dimension" | "codex" | "creative" | "help" | null;
const openPanel = ref<PanelId>(null);
const dimensionSearch = ref("");
const codexSearch = ref("");

function toggle(panel: Exclude<PanelId, null>): void {
  openPanel.value = openPanel.value === panel ? null : panel;
  if (openPanel.value === "codex" || openPanel.value === "creative") ensureAll();
}

/* ---------- V 键开关创造面板（输入框聚焦时不生效，同 TravelMap 的 J/B 约定） ---------- */
function onKey(event: KeyboardEvent): void {
  const target = event.target;
  if (target instanceof HTMLInputElement || target instanceof HTMLTextAreaElement) return;
  if (event.key.toLowerCase() !== "v") return;
  event.preventDefault();
  toggle("creative");
}

onMounted(() => window.addEventListener("keydown", onKey));
onBeforeUnmount(() => window.removeEventListener("keydown", onKey));

/* ---------- 维度 ---------- */
const dimensions = computed(() => {
  void uiVersion.value;
  return bootstrap.value?.dimensions ?? [];
});

const filteredDimensions = computed(() => {
  const query = dimensionSearch.value.trim().toLowerCase();
  if (query === "") return dimensions.value;
  return dimensions.value.filter(
    (dimension) =>
      dimension.name.toLowerCase().includes(query) ||
      String(dimension.id).includes(query),
  );
});

function chooseDimension(id: number): void {
  if (id === currentDimensionId.value) return;
  stopFollow(); // 换维度后旧跟随目标已不在当前维度，显式退出跟随
  switchDimension(id);
  subscribe(id); // WS 重新收窄订阅维度（断线重连也会自动补发）
  pendingCenter.value = true; // 相机等 avatar 在新维度出现后重新居中
  openPanel.value = null;
}

/* ---------- 图鉴 ---------- */
interface CodexEntry {
  kind: "item" | "entity" | "building";
  /** 注册名（nameKey，搜索也匹配它） */
  name: string;
  /** 服务端按 lang 解析好的显示名（displayNameOf 回退注册名） */
  displayName: string;
  /** 服务端按 lang 解析好的描述文本（键回退） */
  description: string;
  creationTime: number;
}

const codexEntries = computed<CodexEntry[]>(() => {
  void uiVersion.value;
  const out: CodexEntry[] = [];
  for (const kind of ["item", "entity", "building"] as const) {
    for (const entry of entriesOf(kind)) {
      out.push({
        kind,
        name: entry.name,
        displayName: displayNameOf(entry),
        description: entry.description,
        creationTime: entry.creationTime,
      });
    }
  }
  return out;
});

const filteredCodex = computed(() => {
  const query = codexSearch.value.trim().toLowerCase();
  if (query === "") return codexEntries.value;
  return codexEntries.value.filter(
    (entry) =>
      entry.name.toLowerCase().includes(query) ||
      entry.displayName.toLowerCase().includes(query) ||
      entry.description.toLowerCase().includes(query),
  );
});

function formatTime(time: number): string {
  if (!Number.isFinite(time) || time <= 0) return "-";
  return new Date(time).toLocaleString();
}
</script>

<template>
  <div class="world-tools">
    <!-- 弹出面板（搜索栏 + 内容；创造面板是独立组件，不进这个通用壳） -->
    <div v-if="openPanel === 'dimension' || openPanel === 'codex' || openPanel === 'help'" class="tools-panel">
      <input
        v-if="openPanel === 'dimension'"
        v-model="dimensionSearch"
        class="tools-search"
        :placeholder="t('oc.game.tools.search')"
      />
      <input
        v-else-if="openPanel === 'codex'"
        v-model="codexSearch"
        class="tools-search"
        :placeholder="t('oc.game.tools.search')"
      />
      <template v-if="openPanel === 'dimension'">
        <button
          v-for="dimension in filteredDimensions"
          :key="dimension.id"
          type="button"
          class="tools-item"
          :class="{ 'tools-item-active': dimension.id === currentDimensionId }"
          @click="chooseDimension(dimension.id)"
        >
          <i class="fa-solid fa-layer-group tools-item-icon"></i>
          <span class="tools-item-name">{{ dimension.name }}</span>
          <span class="tools-item-dim">id {{ dimension.id }}</span>
        </button>
        <p v-if="filteredDimensions.length === 0" class="tools-empty">
          {{ t("oc.game.tools.noResults") }}
        </p>
      </template>
      <template v-else-if="openPanel === 'codex'">
        <button
          v-for="entry in filteredCodex"
          :key="`${entry.kind}:${entry.name}`"
          type="button"
          class="tools-item tools-item-codex"
        >
          <span class="tools-item-name">{{ entry.displayName }}</span>
          <span class="tools-item-desc">{{ entry.description }}</span>
          <span class="tools-item-time">
            {{ t("oc.game.tools.discoveredAt") }}: {{ formatTime(entry.creationTime) }}
          </span>
        </button>
        <p v-if="hasFailed('item') && hasFailed('entity') && hasFailed('building')" class="tools-empty">
          {{ t("oc.game.tools.registryFailed") }}
        </p>
        <p v-else-if="filteredCodex.length === 0" class="tools-empty">
          {{ t("oc.game.tools.noResults") }}
        </p>
      </template>
      <template v-else-if="openPanel === 'help'">
        <p class="tools-help-title">{{ t("oc.game.help.title") }}</p>
        <p class="tools-help-line">{{ t("oc.game.help.select") }}</p>
        <p class="tools-help-line">{{ t("oc.game.help.command") }}</p>
        <p class="tools-help-line">{{ t("oc.game.help.camera") }}</p>
        <p class="tools-help-line">{{ t("oc.game.help.panel") }}</p>
        <p class="tools-help-line">{{ t("oc.game.help.map") }}</p>
        <p class="tools-help-line">{{ t("oc.game.help.creative") }}</p>
        <p class="tools-help-line">{{ t("oc.game.help.debug") }}</p>
      </template>
    </div>

    <!-- 创造模式面板（V 键 / 按钮开关；关闭由面板 emit） -->
    <CreativePanel v-if="openPanel === 'creative'" @close="openPanel = null" />

    <!-- 图标按钮竖排 -->
    <button
      v-for="tool in [
        { id: 'dimension', icon: 'fa-solid fa-layer-group', label: t('oc.game.tools.dimension') },
        { id: 'codex', icon: 'fa-solid fa-book', label: t('oc.game.tools.codex') },
        { id: 'creative', icon: 'fa-solid fa-wand-magic-sparkles', label: t('oc.game.creative.title') },
        { id: 'help', icon: 'fa-solid fa-circle-question', label: t('oc.game.tools.help') },
      ] as const"
      :key="tool.id"
      type="button"
      class="tool-button"
      :class="{ 'tool-button-active': openPanel === tool.id }"
      :title="tool.label"
      @click="toggle(tool.id)"
    >
      <i :class="tool.icon"></i>
    </button>
  </div>
</template>

<style scoped>
.world-tools {
  position: absolute;
  left: 24px;
  bottom: 24px;
  z-index: 25;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
}

.tool-button {
  width: 40px;
  height: 40px;
  margin-top: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--oc-border);
  border-radius: 10px;
  background-color: rgb(32 32 32 / 90%);
  color: var(--oc-text);
  font-size: 17px;
  cursor: pointer;
}

.tool-button:hover,
.tool-button-active {
  color: var(--oc-accent);
  border-color: var(--oc-accent);
  background-color: var(--oc-accent-soft);
}

.tools-panel {
  position: absolute;
  left: 0;
  bottom: 216px; /* 四颗按钮列高 4×40 + 3×8 间距 + 24 基准 = 顶到 208px，面板从其上方浮起 */
  width: 300px;
  max-height: 46vh;
  display: flex;
  flex-direction: column;
  padding: 10px;
  border: 1px solid var(--oc-border);
  border-radius: 10px;
  background-color: rgb(26 26 26 / 96%);
  box-shadow: var(--oc-shadow-1);
  overflow: auto;
}

.tools-search {
  width: 100%;
  height: 30px;
  margin-bottom: 8px;
  font-size: 13px;
  flex-shrink: 0;
}

.tools-item {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 2px;
  width: 100%;
  padding: 8px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--oc-text);
  font-family: inherit;
  font-size: 12px;
  text-align: left;
  cursor: pointer;
}

.tools-item:hover {
  background-color: var(--oc-accent-soft);
}

.tools-item-active {
  color: var(--oc-accent);
}

.tools-item-icon {
  color: var(--oc-text-dim);
}

.tools-item-name {
  font-size: 13px;
}

.tools-item-dim {
  color: var(--oc-text-dim);
}

.tools-item-desc {
  color: var(--oc-text-dim);
}

.tools-item-time {
  color: var(--oc-warn-text);
  font-size: 11px;
}

.tools-empty {
  margin: 8px 0 0;
  color: var(--oc-text-dim);
  font-size: 12px;
}

.tools-help-title {
  margin: 0 0 6px;
  font-size: 13px;
  color: var(--oc-accent);
}

.tools-help-line {
  margin: 2px 0;
  font-size: 12px;
  color: var(--oc-text);
}
</style>
