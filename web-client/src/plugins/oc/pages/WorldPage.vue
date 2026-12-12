<script setup lang="ts">
import { computed, onActivated, onDeactivated, onMounted, onUnmounted, watch } from "vue";
import { useI18n } from "vue-i18n";
import GameCanvas from "../components/GameCanvas.vue";
import DebugOverlay from "../components/DebugOverlay.vue";
import PlayerLocator from "../components/PlayerLocator.vue";
import RadarBox from "../components/RadarBox.vue";
import WorldTools from "../components/WorldTools.vue";
import SelectionPanel from "../components/SelectionPanel.vue";
import SelectionList from "../components/SelectionList.vue";
import { getBootstrap, getPlayer } from "../api/oc";
import {
  disconnectEventBus,
  ensureEventBus,
  eventBusStatusRef,
  eventBusUrl,
  onEvent,
  subscribe,
} from "../composables/event-bus";
import { showError } from "../errors";
import { useOcSessionStore } from "../stores/session";
import * as chunks from "../game/chunks";
import { startPingLoop, stopPingLoop } from "../game/debug";
import * as ordersCache from "../game/orders";
import * as registry from "../game/registry";
import * as textures from "../game/textures";
import {
  applyChange,
  applyOrderUpdate,
  applySnapshot,
  bootstrap as worldBootstrap,
  currentDimensionId,
  pendingCenter,
  playerId,
  resetWorld,
} from "../game/state";

/**
 * OC 游戏主页面（全屏 canvas 世界视图，叠在 TopNav + 侧轨框架内）：
 * - 引导：bootstrap（world/dimensions/engineName/mapName）→ getPlayer（avatar 生成）
 *   → WS 连接 → 订阅当前维度；
 * - WS 帧分发：entity-update → 世界状态 / snapshot → 订阅维度全量快照替换 /
 *   chunk 就绪 → 区块缓存重拉 / order-update → 订单快照热更新；
 * - 生命周期：登录后连接（token 走查询参数），登出断开并清空世界；断线 3s 重连
 *   （composables/event-bus）；KeepAlive 离页暂停 ping 采样。
 */
const { t } = useI18n();
const session = useOcSessionStore();

const unsubscribers: Array<() => void> = [];
let wired = false;

/* ---------- WS 帧接线（幂等；处理器集合随页面卸载解绑） ---------- */
function wireEvents(): void {
  if (wired) return;
  wired = true;
  unsubscribers.push(
    onEvent("entity-update", (frame) => {
      const now = performance.now();
      for (const line of frame.changes) applyChange(line, now);
    }),
    onEvent("snapshot", (frame) => {
      // 订阅回应全量快照：清该维度旧实体后重放（实体条目走 entity-update 同款写入）
      applySnapshot(frame.dimensionId, frame.entities, performance.now());
    }),
    onEvent("chunk", (frame) => {
      chunks.onChunkReady(frame.dimensionId, frame.x, frame.y, performance.now());
    }),
    onEvent("order-update", (frame) => {
      const now = performance.now();
      applyOrderUpdate(frame, now);
      if (frame.hostKind === "entity") ordersCache.markFresh(frame.hostId, now);
    }),
    // instruction-update 无专用 UI（物流指令面板不在游戏页），忽略
  );
}

/* ---------- 引导 ---------- */
async function boot(): Promise<void> {
  try {
    worldBootstrap.value = await getBootstrap();
  } catch (error) {
    showError(error);
    return;
  }
  if (!session.isLoggedIn) return;
  await enterWorld();
}

async function enterWorld(): Promise<void> {
  try {
    const player = await getPlayer(); // 首次调用触发服务端生成 avatar
    playerId.value = player.id;
    if (player.currentDimensionId !== null) {
      currentDimensionId.value = player.currentDimensionId;
    }
  } catch (error) {
    showError(error);
  }
  wireEvents();
  ensureEventBus(() => (session.isLoggedIn ? eventBusUrl(session.jwt) : null));
  subscribe(currentDimensionId.value);
  pendingCenter.value = true; // 相机居中 spawn
  registry.ensureAll();
  startPingLoop();
}

/* ---------- 生命周期 ---------- */
onMounted(() => {
  void boot();
});

onActivated(() => {
  // KeepAlive 回页：已登录则确保通道与采样在跑
  if (session.isLoggedIn) {
    wireEvents();
    ensureEventBus(() => (session.isLoggedIn ? eventBusUrl(session.jwt) : null));
    subscribe(currentDimensionId.value);
    startPingLoop();
  }
});

onDeactivated(() => {
  stopPingLoop();
});

onUnmounted(() => {
  stopPingLoop();
  for (const unsubscribe of unsubscribers) unsubscribe();
  wired = false;
  // 页面彻底卸载才断开（KeepAlive 离页保持连接，回来即续用）
  disconnectEventBus();
});

/* 维度切换（含 WorldTools 面板）→ 丢弃旧维度地形缓存 + 重发订阅帧 */
watch(currentDimensionId, (dimensionId) => {
  chunks.reset();
  subscribe(dimensionId);
});

/* 登录态翻转：登录 = 进入世界；登出 = 断开 + 清空世界 */
watch(
  () => session.isLoggedIn,
  (loggedIn) => {
    if (loggedIn) {
      void enterWorld();
      return;
    }
    disconnectEventBus();
    resetWorld();
    chunks.reset();
    ordersCache.reset();
    registry.reset();
    textures.reset();
    worldBootstrap.value = null;
  },
);

const wsStatusKey = computed(() => `oc.log.ws.${eventBusStatusRef.value}`);
</script>

<template>
  <div class="oc-game">
    <GameCanvas />
    <DebugOverlay />
    <PlayerLocator />
    <RadarBox />
    <SelectionList />
    <WorldTools />
    <SelectionPanel />
    <!-- WS 状态角标（右下） -->
    <p class="oc-game-ws" :data-state="eventBusStatusRef">
      <i class="fa-solid fa-tower-broadcast"></i>
      {{ t(wsStatusKey) }}
    </p>
  </div>
</template>

<style scoped>
/* 全屏游戏视图：盖在 page-area（TopNav 48px + 左轨 56px 之外）上，导航框架保留可见 */
.oc-game {
  position: fixed;
  top: 48px;
  left: 56px;
  right: 0;
  bottom: 0;
  z-index: 10;
  background-color: var(--oc-bg);
  overflow: hidden;
}

.oc-game-ws {
  position: absolute;
  right: 12px;
  bottom: 12px;
  z-index: 15;
  margin: 0;
  padding: 3px 10px;
  border: 1px solid var(--oc-border);
  border-radius: 999px;
  background-color: rgb(16 16 16 / 70%);
  color: var(--oc-text-dim);
  font-size: 11px;
  pointer-events: none;
}

.oc-game-ws[data-state="open"] {
  color: var(--oc-accent);
  border-color: var(--oc-accent);
}
</style>
