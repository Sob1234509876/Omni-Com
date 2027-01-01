<script setup lang="ts">
import { onActivated, onDeactivated, onMounted, onUnmounted, ref, watch } from "vue";
import { gameCamera } from "../game/camera";
import { stopFollow } from "../game/follow";
import { attachGameInput } from "../game/input";
import { GameRenderer } from "../game/render";
import { entities, pendingCenter, playerId, uiVersion } from "../game/state";

/**
 * 游戏画布薄壳：canvas 尺寸自适应（devicePixelRatio 感知）+ 渲染循环/输入的
 * 挂载与暂停。KeepAlive 下离开页面（onDeactivated）停循环、摘输入监听，
 * 回来（onActivated）恢复；首次 avatar 实体出现时相机居中 spawn。
 */
const canvasRef = ref<HTMLCanvasElement | null>(null);
const wrapRef = ref<HTMLDivElement | null>(null);

let renderer: GameRenderer | null = null;
let input: ReturnType<typeof attachGameInput> | null = null;
let observer: ResizeObserver | null = null;
let cssWidth = 0;
let cssHeight = 0;

function syncSize(): void {
  const wrap = wrapRef.value;
  const canvas = canvasRef.value;
  if (wrap === null || canvas === null) return;
  cssWidth = wrap.clientWidth;
  cssHeight = wrap.clientHeight;
  const dpr = window.devicePixelRatio || 1;
  canvas.width = Math.max(1, Math.round(cssWidth * dpr));
  canvas.height = Math.max(1, Math.round(cssHeight * dpr));
  const ctx = canvas.getContext("2d");
  if (ctx !== null) ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  renderer?.setSize(cssWidth, cssHeight);
}

function attach(): void {
  const canvas = canvasRef.value;
  if (canvas === null || renderer !== null) return;
  input = attachGameInput(canvas, gameCamera, () => ({ width: cssWidth, height: cssHeight }));
  renderer = new GameRenderer(canvas, gameCamera, input);
  syncSize();
  observer = new ResizeObserver(() => syncSize());
  observer.observe(wrapRef.value ?? canvas);
  renderer.start();
}

function detach(): void {
  renderer?.stop();
  renderer = null;
  input?.detach();
  input = null;
  observer?.disconnect();
  observer = null;
}

/* spawn 居中：playerId 对应实体进入世界后跳一次（进世界/切维度都会置 pendingCenter） */
watch([uiVersion, playerId], () => {
  if (!pendingCenter.value || playerId.value === null) return;
  const entity = entities.get(playerId.value);
  if (entity === undefined) return;
  stopFollow(); // 出生/换维度重新居中 = 不保留上一处跟随
  gameCamera.cx = entity.x;
  gameCamera.cy = entity.y;
  pendingCenter.value = false;
});

onMounted(() => {
  attach();
});
onActivated(() => {
  attach();
});
onDeactivated(() => {
  detach();
});
onUnmounted(() => {
  detach();
});
</script>

<template>
  <div ref="wrapRef" class="game-canvas">
    <canvas ref="canvasRef" class="game-canvas-surface"></canvas>
  </div>
</template>

<style scoped>
.game-canvas {
  position: absolute;
  inset: 0;
  overflow: hidden;
}

.game-canvas-surface {
  width: 100%;
  height: 100%;
  display: block;
  cursor: crosshair;
}
</style>
