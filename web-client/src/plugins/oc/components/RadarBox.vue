<script setup lang="ts">
import { onActivated, onDeactivated, onMounted, onUnmounted, ref } from "vue";
import { useI18n } from "vue-i18n";
import { gameCamera } from "../game/camera";
import { stopFollow } from "../game/follow";
import { drawRadar, radarToWorld } from "../game/radar";
import { buildPlacing } from "../game/state";

/** 右上角雷达图（160×160 小 canvas）：200ms 周期重画，随相机与实体表刷新 */
const { t } = useI18n();

const SIZE = 160;
const INTERVAL_MS = 200;

const canvasRef = ref<HTMLCanvasElement | null>(null);
let timer: number | null = null;

function draw(): void {
  const canvas = canvasRef.value;
  if (canvas === null) return;
  const ctx = canvas.getContext("2d");
  if (ctx === null) return;
  const dpr = window.devicePixelRatio || 1;
  if (canvas.width !== SIZE * dpr) {
    canvas.width = SIZE * dpr;
    canvas.height = SIZE * dpr;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }
  const accent =
    getComputedStyle(canvas).getPropertyValue("--oc-accent").trim() || "#6060ff";
  // 视野尺寸传画布 CSS 像素（.oc-game 区域 ≈ window 减 TopNav 48px + 左轨 56px），
  // radar 内部按 camera.tileSize 换算瓦片
  drawRadar(ctx, SIZE, SIZE, gameCamera, window.innerWidth - 56, window.innerHeight - 48, accent);
}

// 点击雷达某处：把相机中心移到该点（雷达以相机为中心，点哪儿哪儿就成为新中心）。
// 坐标取相对画布的 CSS 像素，换算与绘制共用 radarPxPerTile
function onClick(event: MouseEvent): void {
  const canvas = canvasRef.value;
  if (canvas === null) return;
  const rect = canvas.getBoundingClientRect();
  const target = radarToWorld(
    event.clientX - rect.left,
    event.clientY - rect.top,
    SIZE,
    SIZE,
    gameCamera,
  );
  stopFollow(); // 点雷达 = 手动把视角挪走，退出跟随
  gameCamera.teleportTo(target.x, target.y);
}

function start(): void {
  if (timer !== null) return;
  draw();
  timer = window.setInterval(draw, INTERVAL_MS);
}

function stop(): void {
  if (timer === null) return;
  window.clearInterval(timer);
  timer = null;
}

onMounted(start);
onActivated(start);
onDeactivated(stop);
onUnmounted(stop);
</script>

<template>
  <div class="radar-box" :title="t('oc.game.radar.title')" :style="{ top: buildPlacing !== null ? '44px' : '8px' }">
    <canvas ref="canvasRef" class="radar-canvas" @click="onClick"></canvas>
  </div>
</template>

<style scoped>
.radar-box {
  position: absolute;
  top: 8px;
  right: 8px;
  /* 建造模式提示显示在正上方时整体下移（WorldPage 的 .oc-game-place-hint），平滑过渡 */
  transition: top 0.15s ease;
  z-index: 15;
  padding: 4px;
  border: 1px solid var(--oc-border);
  border-radius: 8px;
  background-color: rgb(16 16 16 / 70%);
}

.radar-canvas {
  display: block;
  cursor: pointer;
  width: 160px;
  height: 160px;
  border-radius: 6px;
}
</style>
