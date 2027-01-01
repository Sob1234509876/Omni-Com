<script setup lang="ts">
import { computed, nextTick, onActivated, onBeforeUnmount, onDeactivated, onMounted, ref } from "vue";
import { useI18n } from "vue-i18n";
import UiDialog from "../../../shared/components/UiDialog.vue";
import { subscribe } from "../composables/event-bus";
import { gameCamera } from "../game/camera";
import {
  MAP_RADIUS_MAX_TILES,
  MAP_RADIUS_MIN_TILES,
  MAP_WHEEL_FACTOR,
  RADAR_RADIUS_TILES,
  WAYPOINT_LIMIT,
  WAYPOINT_NAME_MAX_CHARS,
  WAYPOINT_PRESET_COLORS,
} from "../game/constants";
import { mouseScreen } from "../game/debug";
import { pauseFollow, resumeFollow, stopFollow } from "../game/follow";
import { clearSavedMapTiles } from "../game/mapTiles";
import { radarPxPerTile, radarToWorld, drawRadar } from "../game/radar";
import {
  bootstrap,
  currentDimensionId,
  pendingCenter,
  switchDimension,
} from "../game/state";
import {
  addWaypoint,
  ensureWaypointsLoaded,
  removeWaypoint,
  waypoints,
} from "../game/waypoints";
import type { OcWaypoint } from "../game/waypoints";
import { showInfo } from "../errors";

/**
 * 旅行地图（J 键开关，模仿 Minecraft 旅行地图模组）：
 * - 全屏大地图 = 放大版雷达（复用 drawRadar：地块颜色 + 实体/建筑/传送门/路标点），
 *   以相机当前位置为初始中心；滚轮以鼠标为锚缩放覆盖半径、左键拖拽平移；
 * - 右键某点弹上下文菜单：「视野移动到此处」（teleportTo 后关地图）/「在此处创建路标」
 *   （弹对话框填名称 + 预设色板选色，确认后写 localStorage）；
 * - 左侧栏列出全部路标（跨维度）：颜色点 + 名称 + 地点（维度名 + 取整坐标）；点击 =
 *   视野跳到该路标（跨维度顺带切维度），×按钮删除；
 * - B 键（不依赖地图开关）：以游戏画布上鼠标悬停的世界坐标打开同一个创建对话框。
 * 路标数据是纯客户端的（game/waypoints.ts，localStorage 按账号分键），无服务端接口。
 */
const { t } = useI18n();

const open = ref(false);
const clearDialogOpen = ref(false);
const clearing = ref(false);
const wrapRef = ref<HTMLDivElement | null>(null);
const canvasRef = ref<HTMLCanvasElement | null>(null);
const nameInputRef = ref<HTMLInputElement | null>(null);

const presetColors = WAYPOINT_PRESET_COLORS;
const nameMaxChars = WAYPOINT_NAME_MAX_CHARS;

/* ---------- 地图视图状态（非响应式：绘制由 200ms 周期 + 交互后立即触发） ---------- */
let mapCx = 0;
let mapCy = 0;
let mapRadius = RADAR_RADIUS_TILES;
let timer: number | null = null;
/* 拖拽平移进行中的状态 */
let dragging = false;
let dragStartX = 0;
let dragStartY = 0;
let dragStartCx = 0;
let dragStartCy = 0;

/* ---------- 右键菜单 / 创建对话框 ---------- */
interface MapMenu {
  /** 菜单弹出点（画布 CSS 像素） */
  x: number;
  y: number;
  /** 菜单锚点的世界坐标 */
  wx: number;
  wy: number;
}
const menu = ref<MapMenu | null>(null);
const dialog = ref<{ wx: number; wy: number } | null>(null);
const newName = ref("");
const newColor = ref<string>(WAYPOINT_PRESET_COLORS[0] ?? "#e05050");

/** 菜单不越出画布右/下缘 */
const menuStyle = computed(() => {
  const target = menu.value;
  if (target === null) return {};
  const width = wrapRef.value?.clientWidth ?? 800;
  const height = wrapRef.value?.clientHeight ?? 600;
  return {
    left: `${Math.min(target.x, width - 200)}px`,
    top: `${Math.min(target.y, height - 100)}px`,
  };
});

/* ---------- 开关与绘制 ---------- */
function draw(): void {
  const wrap = wrapRef.value;
  const canvas = canvasRef.value;
  if (wrap === null || canvas === null) return;
  const cssWidth = wrap.clientWidth;
  const cssHeight = wrap.clientHeight;
  if (cssWidth <= 0 || cssHeight <= 0) return;
  const ctx = canvas.getContext("2d");
  if (ctx === null) return;
  const dpr = window.devicePixelRatio || 1;
  const targetWidth = Math.round(cssWidth * dpr);
  const targetHeight = Math.round(cssHeight * dpr);
  if (canvas.width !== targetWidth || canvas.height !== targetHeight) {
    canvas.width = targetWidth;
    canvas.height = targetHeight;
  }
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  const accent =
    getComputedStyle(canvas).getPropertyValue("--oc-accent").trim() || "#6060ff";
  drawRadar(ctx, cssWidth, cssHeight, gameCamera, window.innerWidth - 56, window.innerHeight - 48, accent, {
    center: { x: mapCx, y: mapCy },
    radiusTiles: mapRadius,
    waypointLabels: true,
    terrainDim: 0.25,
  });
}

function startTimer(): void {
  if (timer !== null) return;
  draw();
  timer = window.setInterval(draw, 200);
}

function stopTimer(): void {
  if (timer === null) return;
  window.clearInterval(timer);
  timer = null;
}

function openMap(): void {
  ensureWaypointsLoaded();
  mapCx = gameCamera.cx;
  mapCy = gameCamera.cy;
  mapRadius = RADAR_RADIUS_TILES;
  menu.value = null;
  clearDialogOpen.value = false;
  pauseFollow(); // 在地图里看别处时，镜头别继续跟着单位跑（关地图后恢复）
  open.value = true;
  startTimer();
}

function close(): void {
  open.value = false;
  stopTimer();
  menu.value = null;
  clearDialogOpen.value = false;
  dragging = false;
  resumeFollow();
}

/* ---------- 已探索地图记忆：清空 ---------- */
function openClearDialog(): void {
  clearDialogOpen.value = true;
}

async function confirmClearMap(): Promise<void> {
  if (clearing.value) return;
  clearing.value = true;
  try {
    const removed = await clearSavedMapTiles();
    showInfo(t("oc.game.waypoints.clearMapDone", { count: removed }));
    draw();
  } finally {
    clearing.value = false;
  }
}

function toggle(): void {
  if (open.value) close();
  else openMap();
}

/** 事件坐标 → 画布 CSS 像素（offsetX 相对 target 会随浮层漂移，统一按容器 rect 换算） */
function localPoint(event: MouseEvent): { x: number; y: number } {
  const rect = wrapRef.value?.getBoundingClientRect();
  return { x: event.clientX - (rect?.left ?? 0), y: event.clientY - (rect?.top ?? 0) };
}

function viewOptions(): { center: { x: number; y: number }; radiusTiles: number } {
  return { center: { x: mapCx, y: mapCy }, radiusTiles: mapRadius };
}

/* ---------- 拖拽平移 / 滚轮缩放 / 右键菜单 ---------- */
function onMouseDown(event: MouseEvent): void {
  if (event.button !== 0) return;
  menu.value = null;
  dragging = true;
  const point = localPoint(event);
  dragStartX = point.x;
  dragStartY = point.y;
  dragStartCx = mapCx;
  dragStartCy = mapCy;
}

function onMouseMove(event: MouseEvent): void {
  if (!dragging) return;
  const point = localPoint(event);
  const width = wrapRef.value?.clientWidth ?? 1;
  const scale = radarPxPerTile(width, mapRadius);
  mapCx = dragStartCx - (point.x - dragStartX) / scale;
  mapCy = dragStartCy - (point.y - dragStartY) / scale;
  draw();
}

// 容器内 mouseup 之外再挂一个 window 级兜底：拖到地图外松开鼠标也能结束拖拽
function onWindowMouseUp(event: MouseEvent): void {
  if (event.button === 0) dragging = false;
}

/** 滚轮缩放覆盖半径（deltaY<0 = 放大 = 半径缩小），以鼠标点为锚（世界点保持原屏幕位置） */
function onWheel(event: WheelEvent): void {
  event.preventDefault();
  const wrap = wrapRef.value;
  if (wrap === null) return;
  const point = localPoint(event);
  const width = wrap.clientWidth;
  const height = wrap.clientHeight;
  const before = radarToWorld(point.x, point.y, width, height, gameCamera, viewOptions());
  const factor = event.deltaY < 0 ? 1 / MAP_WHEEL_FACTOR : MAP_WHEEL_FACTOR;
  mapRadius = Math.min(MAP_RADIUS_MAX_TILES, Math.max(MAP_RADIUS_MIN_TILES, mapRadius * factor));
  const after = radarToWorld(point.x, point.y, width, height, gameCamera, viewOptions());
  mapCx += before.x - after.x;
  mapCy += before.y - after.y;
  draw();
}

function onContextMenu(event: MouseEvent): void {
  event.preventDefault();
  const wrap = wrapRef.value;
  if (wrap === null) return;
  const point = localPoint(event);
  const world = radarToWorld(point.x, point.y, wrap.clientWidth, wrap.clientHeight, gameCamera, viewOptions());
  menu.value = { x: point.x, y: point.y, wx: world.x, wy: world.y };
}

/* ---------- 菜单动作 ---------- */
function moveViewToMenuPoint(): void {
  const target = menu.value;
  if (target === null) return;
  stopFollow(); // 手动把视野移走 = 退出跟随
  gameCamera.teleportTo(target.wx, target.wy);
  menu.value = null;
  close();
}

function createAtMenuPoint(): void {
  const target = menu.value;
  if (target === null) return;
  openCreateDialog(target.wx, target.wy);
}

/* ---------- 创建对话框 ---------- */
function openCreateDialog(worldX: number, worldY: number): void {
  ensureWaypointsLoaded();
  if (waypoints.value.length >= WAYPOINT_LIMIT) {
    showInfo(t("oc.game.waypoints.limitReached"));
    return;
  }
  dialog.value = { wx: worldX, wy: worldY };
  newName.value = t("oc.game.waypoints.defaultName", { n: waypoints.value.length + 1 });
  newColor.value = WAYPOINT_PRESET_COLORS[0] ?? "#e05050";
  menu.value = null;
  void nextTick(() => nameInputRef.value?.focus());
}

function confirmCreate(): void {
  const target = dialog.value;
  if (target === null) return;
  const name = newName.value.trim();
  if (name.length === 0) {
    showInfo(t("oc.game.waypoints.nameRequired"));
    return;
  }
  const created = addWaypoint({
    name,
    dimensionId: currentDimensionId.value,
    x: target.wx,
    y: target.wy,
    color: newColor.value,
  });
  if (created === null) {
    // addWaypoint 的兜底校验（上限/颜色）失败：上限在打开前已拦，这里多用于颜色异常
    showInfo(t("oc.game.waypoints.limitReached"));
    return;
  }
  showInfo(t("oc.game.waypoints.created", { name: created.name }));
  dialog.value = null;
  draw();
}

function cancelCreate(): void {
  dialog.value = null;
}

/* ---------- B 键：在游戏画布鼠标指向处创建 ---------- */
function createAtMouse(): void {
  if (dialog.value !== null) return;
  const screen = mouseScreen.value;
  if (!screen.inside) {
    showInfo(t("oc.game.waypoints.mouseOutside"));
    return;
  }
  // 游戏画布盖在 TopNav(48px) + 左轨(56px) 之外的视口里，鼠标屏幕坐标按此换算世界坐标
  const width = window.innerWidth - 56;
  const height = window.innerHeight - 48;
  openCreateDialog(
    gameCamera.screenToWorldX(screen.x, width),
    gameCamera.screenToWorldY(screen.y, height),
  );
}

/* ---------- 键盘：J 开关地图 / B 创建路标（输入框聚焦时不生效） ---------- */
function onKey(event: KeyboardEvent): void {
  const target = event.target;
  if (target instanceof HTMLInputElement || target instanceof HTMLTextAreaElement) return;
  if (event.key.length !== 1) return;
  const key = event.key.toLowerCase();
  if (key !== "j" && key !== "b") return;
  if (dialog.value !== null || clearDialogOpen.value) return; // 对话框输入期间不抢键
  event.preventDefault();
  if (key === "j") toggle();
  else createAtMouse();
}

/* ---------- 左侧路标列表 ---------- */
/** 地点文案：维度显示名（bootstrap 查不到 = 维度 N）+ 取整坐标 */
function locationText(waypoint: OcWaypoint): string {
  const dimension = (bootstrap.value?.dimensions ?? []).find(
    (item) => item.id === waypoint.dimensionId,
  );
  const dimensionName =
    dimension?.name ?? t("oc.game.waypoints.dimensionFallback", { n: waypoint.dimensionId });
  return `${dimensionName} (${Math.round(waypoint.x)}, ${Math.round(waypoint.y)})`;
}

/** 点击路标：视野跳过去；跨维度顺带切维度（PlayerLocator 同款 switchDimension+subscribe） */
function gotoWaypoint(waypoint: OcWaypoint): void {
  if (waypoint.dimensionId !== currentDimensionId.value) {
    switchDimension(waypoint.dimensionId);
    subscribe(waypoint.dimensionId); // WS 重新收窄订阅维度（断线重连也会自动补发）
    showInfo(t("oc.game.waypoints.switchedDimension"));
  }
  pendingCenter.value = false; // 用户显式定位到已知坐标，不等 spawn 居中逻辑再覆盖
  stopFollow(); // 跳到路标 = 手动把视角挪走，退出跟随
  gameCamera.teleportTo(waypoint.x, waypoint.y);
  close();
}

function deleteWaypoint(waypoint: OcWaypoint): void {
  removeWaypoint(waypoint.id);
  draw();
}

/* ---------- 生命周期 ---------- */
onMounted(() => {
  window.addEventListener("keydown", onKey);
  window.addEventListener("mouseup", onWindowMouseUp);
});
onBeforeUnmount(() => {
  window.removeEventListener("keydown", onKey);
  window.removeEventListener("mouseup", onWindowMouseUp);
  stopTimer();
});
onDeactivated(stopTimer);
onActivated(() => {
  if (open.value) startTimer();
});
</script>

<template>
  <div
    v-if="open"
    ref="wrapRef"
    class="travel-map"
    @mousedown="onMouseDown"
    @mousemove="onMouseMove"
    @wheel="onWheel"
    @contextmenu="onContextMenu"
  >
    <canvas ref="canvasRef" class="travel-canvas"></canvas>

    <!-- 标题与操作提示 -->
    <p class="travel-title">{{ t("oc.game.waypoints.mapTitle") }}</p>
    <p class="travel-hint">{{ t("oc.game.waypoints.mapHint") }}</p>

    <!-- 左侧路标列表（全部维度） -->
    <div class="travel-list" @mousedown.stop @contextmenu.prevent.stop>
      <p class="travel-caption">{{ t("oc.game.waypoints.listTitle") }}</p>
      <p v-if="waypoints.length === 0" class="travel-empty">
        {{ t("oc.game.waypoints.empty") }}
      </p>
      <div v-for="waypoint in waypoints" :key="waypoint.id" class="travel-waypoint">
        <span class="travel-dot" :style="{ backgroundColor: waypoint.color }"></span>
        <button type="button" class="travel-waypoint-main" @click="gotoWaypoint(waypoint)">
          <span class="travel-waypoint-name">{{ waypoint.name }}</span>
          <span class="travel-waypoint-loc">{{ locationText(waypoint) }}</span>
        </button>
        <button
          type="button"
          class="travel-waypoint-del"
          :title="t('oc.game.waypoints.delete')"
          @click="deleteWaypoint(waypoint)"
        >
          <i class="fa-solid fa-xmark"></i>
        </button>
      </div>
      <button
        type="button"
        class="travel-clear"
        :title="t('oc.game.waypoints.clearMapHint')"
        :disabled="clearing"
        @click="openClearDialog"
      >
        <i class="fa-solid fa-eraser"></i>
        {{ t("oc.game.waypoints.clearMap") }}
      </button>
    </div>

    <!-- 右键上下文菜单 -->
    <div v-if="menu !== null" class="travel-menu" :style="menuStyle" @mousedown.stop @contextmenu.prevent.stop>
      <button type="button" class="travel-menu-item" @click="moveViewToMenuPoint">
        <i class="fa-solid fa-crosshairs"></i>
        {{ t("oc.game.waypoints.moveToView") }}
      </button>
      <button type="button" class="travel-menu-item" @click="createAtMenuPoint">
        <i class="fa-solid fa-flag"></i>
        {{ t("oc.game.waypoints.createHere") }}
      </button>
    </div>
  </div>

  <!-- 创建路标对话框（独立于地图开关：B 键在地图关闭时也能唤出，居中于视口） -->
  <div v-if="dialog !== null" class="travel-dialog" @mousedown.stop @contextmenu.prevent.stop>
    <p class="travel-dialog-title">{{ t("oc.game.waypoints.createTitle") }}</p>
    <label class="travel-field">
      <span class="travel-field-label">{{ t("oc.game.waypoints.nameLabel") }}</span>
      <input
        ref="nameInputRef"
        v-model="newName"
        type="text"
        :maxlength="nameMaxChars"
        :placeholder="t('oc.game.waypoints.namePlaceholder')"
        @keydown.enter.prevent="confirmCreate"
        @keydown.esc.stop.prevent="cancelCreate"
      />
    </label>
    <p class="travel-field-label">{{ t("oc.game.waypoints.colorLabel") }}</p>
    <div class="travel-colors">
      <button
        v-for="color in presetColors"
        :key="color"
        type="button"
        class="travel-color"
        :class="{ 'travel-color-active': color === newColor }"
        :style="{ backgroundColor: color }"
        @click="newColor = color"
      ></button>
    </div>
    <div class="travel-dialog-actions">
      <button type="button" class="travel-cancel" @click="cancelCreate">
        {{ t("oc.game.waypoints.cancel") }}
      </button>
      <button type="button" class="travel-confirm" @click="confirmCreate">
        {{ t("oc.game.waypoints.confirm") }}
      </button>
    </div>
  </div>

  <!-- 清空已探索地图记忆：删除本账号在本服务器/本世界保存的地形小图（所有维度） -->
  <UiDialog
    v-model:open="clearDialogOpen"
    :title="t('oc.game.waypoints.clearMapTitle')"
    @confirm="confirmClearMap"
  >
    <p class="travel-clear-confirm">{{ t("oc.game.waypoints.clearMapConfirm") }}</p>
  </UiDialog>
</template>

<style scoped>
/* 全屏地图：盖住 .oc-game 内的所有浮层（雷达/工具/选择列表 z-index 15~25） */
.travel-map {
  position: fixed;
  top: 48px;
  left: 56px;
  right: 0;
  bottom: 0;
  z-index: 30;
  overflow: hidden;
  background-color: rgb(10 10 12 / 92%);
  cursor: crosshair;
}

.travel-canvas {
  width: 100%;
  height: 100%;
  display: block;
}

.travel-title {
  position: absolute;
  top: 10px;
  left: 50%;
  transform: translateX(-50%);
  z-index: 32;
  margin: 0;
  padding: 4px 14px;
  border: 1px solid var(--oc-border);
  border-radius: 999px;
  background-color: rgb(16 16 16 / 78%);
  color: var(--oc-accent);
  font-size: 13px;
  letter-spacing: 1px;
  pointer-events: none;
}

.travel-hint {
  position: absolute;
  bottom: 10px;
  left: 50%;
  transform: translateX(-50%);
  z-index: 32;
  margin: 0;
  padding: 3px 12px;
  border: 1px solid var(--oc-border);
  border-radius: 999px;
  background-color: rgb(16 16 16 / 78%);
  color: var(--oc-text-dim);
  font-size: 11px;
  white-space: nowrap;
  pointer-events: none;
}

/* 左侧路标列表（全部维度；样式对齐 selection-list / tools-panel 同族变量） */
.travel-list {
  position: absolute;
  top: 12px;
  left: 12px;
  bottom: 12px;
  width: 240px;
  z-index: 32;
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 8px;
  border: 1px solid var(--oc-border);
  border-radius: 10px;
  background-color: rgb(16 16 16 / 82%);
  overflow-y: auto;
}

.travel-caption {
  margin: 0 0 4px;
  font-size: 11px;
  color: var(--oc-text-dim);
  text-transform: uppercase;
  letter-spacing: 0.5px;
}

.travel-empty {
  margin: 4px 0 0;
  color: var(--oc-text-dim);
  font-size: 12px;
  line-height: 1.5;
}

.travel-waypoint {
  display: flex;
  align-items: center;
  gap: 6px;
}

.travel-dot {
  flex-shrink: 0;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  border: 1px solid rgb(255 255 255 / 60%);
}

.travel-waypoint-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 1px;
  padding: 5px 6px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--oc-text);
  font-family: inherit;
  font-size: 12px;
  text-align: left;
  cursor: pointer;
}

.travel-waypoint-main:hover {
  background-color: var(--oc-accent-soft);
}

.travel-waypoint-name {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
}

.travel-waypoint-loc {
  color: var(--oc-text-dim);
  font-size: 11px;
}

.travel-waypoint-del {
  flex-shrink: 0;
  width: 22px;
  height: 22px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--oc-border);
  border-radius: 6px;
  background: transparent;
  color: var(--oc-text-dim);
  font-size: 11px;
  cursor: pointer;
}

.travel-waypoint-del:hover {
  color: var(--oc-warn-text);
  border-color: var(--oc-warn-text);
}

.travel-clear {
  margin-top: auto;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 6px 8px;
  border: 1px solid var(--oc-border);
  border-radius: 6px;
  background: transparent;
  color: var(--oc-text-dim);
  font-family: inherit;
  font-size: 12px;
  cursor: pointer;
}

.travel-clear:hover:not(:disabled) {
  color: var(--oc-warn-text);
  border-color: var(--oc-warn-text);
}

.travel-clear:disabled {
  opacity: 0.5;
  cursor: default;
}

.travel-clear-confirm {
  margin: 0;
  color: var(--oc-text);
  font-size: 13px;
  line-height: 1.6;
}

/* 右键上下文菜单 */
.travel-menu {
  position: absolute;
  z-index: 34;
  min-width: 180px;
  display: flex;
  flex-direction: column;
  padding: 4px;
  border: 1px solid var(--oc-border);
  border-radius: 8px;
  background-color: rgb(26 26 26 / 96%);
  box-shadow: var(--oc-shadow-1);
}

.travel-menu-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 10px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--oc-text);
  font-family: inherit;
  font-size: 12px;
  text-align: left;
  cursor: pointer;
}

.travel-menu-item:hover {
  background-color: var(--oc-accent-soft);
  color: var(--oc-accent);
}

/* 创建路标对话框（视口居中；独立于地图开关，B 键随时唤出） */
.travel-dialog {
  position: fixed;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  z-index: 40;
  width: 300px;
  padding: 12px;
  border: 1px solid var(--oc-border);
  border-radius: 10px;
  background-color: rgb(26 26 26 / 96%);
  box-shadow: var(--oc-shadow-1);
}

.travel-dialog-title {
  margin: 0 0 10px;
  font-size: 13px;
  color: var(--oc-accent);
}

.travel-field {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin-bottom: 10px;
}

.travel-field-label {
  margin: 0 0 6px;
  color: var(--oc-text-dim);
  font-size: 12px;
}

.travel-field input {
  height: 30px;
  font-size: 13px;
}

.travel-colors {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 12px;
}

.travel-color {
  width: 24px;
  height: 24px;
  padding: 0;
  border: 2px solid transparent;
  border-radius: 6px;
  cursor: pointer;
}

.travel-color-active {
  border-color: var(--oc-accent);
  outline: 1px solid rgb(255 255 255 / 60%);
}

.travel-dialog-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.travel-cancel,
.travel-confirm {
  padding: 5px 14px;
  border-radius: 6px;
  background: transparent;
  font-family: inherit;
  font-size: 12px;
  cursor: pointer;
}

.travel-cancel {
  border: 1px solid var(--oc-border);
  color: var(--oc-text-dim);
}

.travel-cancel:hover {
  color: var(--oc-text);
  border-color: var(--oc-text-dim);
}

.travel-confirm {
  border: 1px solid var(--oc-accent);
  background-color: var(--oc-accent-soft);
  color: var(--oc-accent);
}
</style>
