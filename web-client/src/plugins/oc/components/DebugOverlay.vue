<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from "vue";
import { useI18n } from "vue-i18n";
import {
  SERVER_MASKED,
  debugMode,
  mouseScreen,
  pingMs,
  serverAddress,
  serverTps,
  setDebugMode,
} from "../game/debug";
import { gameCamera } from "../game/camera";
import { bootstrap, currentDimension } from "../game/state";

/**
 * F3 调试浮层（左上角）：F3 切换显示/隐藏（preventDefault）。行数据源：
 * Server（默认打码，悬浮显示 oc.base-url 或同源代理说明）/ Ping（5s 采样 RTT）/
 * TPS（服务端最近一秒实测 tick 数，随 ping 采样）/ Engine / Map（bootstrap）/ Dimension（当前维度名）/ Position（鼠标世界坐标，
 * 由输入模块的画布屏幕坐标经相机换算）。末行为 Debug 模式开关：开 = 弹诊断类
 * toast（任务发送/受理/丢弃流转），关 = normal 模式安静；localStorage 持久化。
 */
const { t } = useI18n();

const visible = ref(false);
const revealServer = ref(false);

function onKey(event: KeyboardEvent): void {
  if (event.key === "F3") {
    event.preventDefault();
    visible.value = !visible.value;
  }
}

onMounted(() => {
  window.addEventListener("keydown", onKey);
});
onBeforeUnmount(() => {
  window.removeEventListener("keydown", onKey);
});

const engineName = computed(() => bootstrap.value?.engineName ?? "-");
const mapName = computed(() => bootstrap.value?.mapName ?? "-");
const dimensionName = computed(() => currentDimension()?.name ?? "-");

/* 游戏区固定盖在 TopNav(48px) + 左轨(56px) 之外的视口里，宽高据此换算 */
const positionText = computed(() => {
  const screen = mouseScreen.value;
  const width = window.innerWidth - 56;
  const height = window.innerHeight - 48;
  const x = gameCamera.screenToWorldX(screen.x, width);
  const y = gameCamera.screenToWorldY(screen.y, height);
  return `${x.toFixed(1)}, ${y.toFixed(1)}`;
});

const serverShown = computed(() => (revealServer.value ? serverAddress() : SERVER_MASKED));

const rows = computed(() => [
  { label: t("oc.game.debug.server"), value: serverShown.value, reveal: true },
  {
    label: t("oc.game.debug.ping"),
    value: pingMs.value >= 0 ? `${pingMs.value}ms` : "-",
    reveal: false,
  },
  {
    label: t("oc.game.debug.tps"),
    value: serverTps.value >= 0 ? serverTps.value.toFixed(0) : "-",
    reveal: false,
  },
  { label: t("oc.game.debug.engine"), value: engineName.value, reveal: false },
  { label: t("oc.game.debug.map"), value: mapName.value, reveal: false },
  { label: t("oc.game.debug.dimension"), value: dimensionName.value, reveal: false },
  { label: t("oc.game.debug.position"), value: positionText.value, reveal: false },
]);
</script>

<template>
  <div v-if="visible" class="debug-overlay">
    <p
      v-for="row in rows"
      :key="row.label"
      class="debug-row"
      @mouseenter="row.reveal && (revealServer = true)"
      @mouseleave="row.reveal && (revealServer = false)"
    >
      <span class="debug-label">{{ row.label }}</span>
      <span class="debug-value">{{ row.value }}</span>
    </p>
    <p class="debug-row">
      <span class="debug-label">{{ t("oc.game.debug.mode") }}</span>
      <button
        type="button"
        class="debug-toggle"
        :data-on="debugMode"
        @click="setDebugMode(!debugMode)"
      >
        {{ debugMode ? t("oc.game.debug.modeOn") : t("oc.game.debug.modeOff") }}
      </button>
    </p>
    <p class="debug-hint">{{ t("oc.game.debug.hint") }}</p>
  </div>
</template>

<style scoped>
.debug-overlay {
  position: absolute;
  top: 8px;
  left: 8px;
  z-index: 20;
  padding: 8px 10px;
  border: 1px solid var(--oc-border);
  border-radius: 8px;
  background-color: rgb(16 16 16 / 82%);
  font-size: 12px;
  line-height: 1.6;
  pointer-events: auto;
  user-select: none;
}

.debug-row {
  margin: 0;
  display: flex;
  gap: 8px;
}

.debug-label {
  color: var(--oc-text-dim);
  min-width: 82px;
}

.debug-value {
  color: var(--oc-text);
  word-break: break-all;
}

.debug-hint {
  margin: 4px 0 0;
  color: var(--oc-text-dim);
  font-size: 10px;
}

.debug-toggle {
  padding: 0 8px;
  border: 1px solid var(--oc-border);
  border-radius: 999px;
  background-color: transparent;
  color: var(--oc-text-dim);
  font-size: 11px;
  cursor: pointer;
}

.debug-toggle[data-on="true"] {
  color: var(--oc-accent);
  border-color: var(--oc-accent);
}
</style>
