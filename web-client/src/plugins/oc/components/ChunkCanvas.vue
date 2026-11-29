<script setup lang="ts">
import { onMounted, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import type { OcChunkView, OcLiveObject } from "../api/types";

/**
 * 区块画布：渲染优先走服务端下发的 renders 单色指令（每区块 4096 条、一瓦一条，
 * 颜色直接采用 instruction.color，世界坐标 x/y → 画布像素沿用实体/建筑同款换算）；
 * renders 缺失或长度异常（≠4096）时回退 palette+indices + 本地颜色表（旧服务端兜底）。
 * 实体画小方块、建筑画占地框，选中描边。瓦片颜色是游戏内容数据（非主题色），
 * 兜底颜色表保留作 palette 回退；选中/描边等 UI 色读 --oc-* 变量。
 */
const props = defineProps<{
  chunk: OcChunkView | null;
  /** 叠加的实时对象（已合并区块快照与 WS 事件流） */
  objects: OcLiveObject[];
  selectedId: number | null;
}>();

const emit = defineEmits<{
  select: [id: number | null];
}>();

const { t } = useI18n();

const CHUNK_TILES = 64;
const TILE_PX = 8;
const CANVAS_PX = CHUNK_TILES * TILE_PX;
/** renders 主路径的钉死长度：一瓦一条，共 4096 条 */
const RENDER_COUNT = CHUNK_TILES * CHUNK_TILES;

/**
 * renders 主路径有效性：非空数组且长度恰好 4096。
 * 缺失（旧服务端尚未带该字段）或长度异常时一律回退 palette+indices 兜底。
 */
function rendersValid(chunk: OcChunkView): boolean {
  return Array.isArray(chunk.renders) && chunk.renders.length === RENDER_COUNT;
}

/** palette 名 → 瓦片填充色（仅兜底路径用；值对齐服务端 OcEngineNoiseChunkGenerator 的 *_COLOR 常量） */
const TILE_COLORS: Record<string, string> = {
  water: "#3b6ea5",
  sand: "#d8c690",
  grass: "#5a9e4b",
  forest: "#2e7d32",
  hill: "#8a8f98",
  rock: "#6b6f76",
};
const UNKNOWN_TILE_COLOR = "#333333";

const canvasRef = ref<HTMLCanvasElement | null>(null);

/** 画布里读主题色：CSS 变量在 canvas 上下文里不生效，需取计算样式 */
function cssVar(name: string, fallback: string): string {
  const canvas = canvasRef.value;
  if (canvas === null) return fallback;
  const value = getComputedStyle(canvas).getPropertyValue(name).trim();
  return value !== "" ? value : fallback;
}

function tileColor(name: string | undefined): string {
  if (name === undefined) return UNKNOWN_TILE_COLOR;
  return TILE_COLORS[name] ?? UNKNOWN_TILE_COLOR;
}

/** palette 名 → 图例条目（保序去重；图例固定按 palette 展示，renders 主路径下色块为兜底表近似色） */
function legendEntries(palette: string[]): Array<{ name: string; color: string }> {
  const seen = new Set<string>();
  const out: Array<{ name: string; color: string }> = [];
  for (const name of palette) {
    if (seen.has(name)) continue;
    seen.add(name);
    out.push({ name, color: tileColor(name) });
  }
  return out;
}

function draw(): void {
  const canvas = canvasRef.value;
  if (canvas === null) return;
  const ctx = canvas.getContext("2d");
  if (ctx === null) return;

  ctx.clearRect(0, 0, CANVAS_PX, CANVAS_PX);

  const chunk = props.chunk;
  if (chunk === null) return;

  // 原点：本区块左上角的瓦片坐标（世界坐标 → 画布像素统一换算）
  const originX = chunk.x * CHUNK_TILES;
  const originY = chunk.y * CHUNK_TILES;

  if (rendersValid(chunk)) {
    // 主路径：服务端 renders 单色指令，指令 x/y 即瓦片世界坐标（double，无需换算），
    // 颜色直接作 fillStyle；越界矩形由画布自动裁剪，无副作用
    for (const instruction of chunk.renders) {
      const px = (instruction.x - originX) * TILE_PX;
      const py = (instruction.y - originY) * TILE_PX;
      ctx.fillStyle = instruction.color;
      ctx.fillRect(px, py, TILE_PX, TILE_PX);
    }
  } else {
    // 兜底路径（renders 缺失或长度异常时的旧契约回退，保留勿删）：
    // indices 行主序，index = ty * 64 + tx，经本地颜色表映射填色；未知下标落兜底色
    for (let ty = 0; ty < CHUNK_TILES; ty++) {
      for (let tx = 0; tx < CHUNK_TILES; tx++) {
        const index = ty * CHUNK_TILES + tx;
        const paletteName = chunk.palette[chunk.indices[index] ?? -1];
        ctx.fillStyle = tileColor(paletteName);
        ctx.fillRect(tx * TILE_PX, ty * TILE_PX, TILE_PX, TILE_PX);
      }
    }
  }
  const entityColor = cssVar("--oc-text", "#e0e0e0");
  const buildingColor = cssVar("--oc-warn-text", "#ffefb8");
  const selectColor = cssVar("--oc-accent", "#6060ff");

  for (const object of props.objects) {
    if (object.dimensionId !== chunk.dimensionId) continue;

    if (object.width !== null) {
      // 建筑：占地 width×height 瓦片的描边框
      const px = (object.x - originX) * TILE_PX;
      const py = (object.y - originY) * TILE_PX;
      const pw = object.width * TILE_PX;
      const ph = (object.height ?? 1) * TILE_PX;
      ctx.strokeStyle = buildingColor;
      ctx.lineWidth = 1;
      ctx.strokeRect(px + 0.5, py + 0.5, pw - 1, ph - 1);
      if (object.id === props.selectedId) {
        ctx.strokeStyle = selectColor;
        ctx.lineWidth = 2;
        ctx.strokeRect(px + 1, py + 1, pw - 2, ph - 2);
      }
    } else {
      // 实体：中心小方块（x/y 是连续瓦片坐标）
      const px = (object.x - originX) * TILE_PX;
      const py = (object.y - originY) * TILE_PX;
      ctx.fillStyle = entityColor;
      ctx.fillRect(px - 3, py - 3, 6, 6);
      if (object.id === props.selectedId) {
        ctx.strokeStyle = selectColor;
        ctx.lineWidth = 2;
        ctx.strokeRect(px - 5, py - 5, 10, 10);
      }
    }
  }
}

/** 画布点击：命中建筑占地 → 建筑 id；否则取 0.75 瓦片内最近实体；都没有 → 取消选中 */
function onClick(event: MouseEvent): void {
  const chunk = props.chunk;
  if (chunk === null) return;
  const tileX = chunk.x * CHUNK_TILES + Math.floor(event.offsetX / TILE_PX);
  const tileY = chunk.y * CHUNK_TILES + Math.floor(event.offsetY / TILE_PX);

  for (const object of props.objects) {
    if (object.dimensionId !== chunk.dimensionId || object.width === null)
      continue;
    const width = object.width;
    const height = object.height ?? 1;
    if (
      tileX >= object.x &&
      tileX < object.x + width &&
      tileY >= object.y &&
      tileY < object.y + height
    ) {
      emit("select", object.id);
      return;
    }
  }

  let nearestId: number | null = null;
  let nearestDistance = 0.75;
  for (const object of props.objects) {
    if (object.dimensionId !== chunk.dimensionId || object.width !== null)
      continue;
    const distance = Math.hypot(object.x + 0.5 - tileX, object.y + 0.5 - tileY);
    if (distance <= nearestDistance) {
      nearestId = object.id;
      nearestDistance = distance;
    }
  }
  emit("select", nearestId);
}

onMounted(draw);
watch(
  () => [props.chunk, props.objects, props.selectedId] as const,
  () => draw(),
  { deep: true },
);
</script>

<template>
  <div class="chunk-canvas">
    <canvas
      ref="canvasRef"
      class="chunk-canvas-surface"
      :width="CANVAS_PX"
      :height="CANVAS_PX"
      @click="onClick"
    ></canvas>
    <p v-if="chunk === null" class="chunk-canvas-empty">
      {{ t("oc.chunk.noChunk") }}
    </p>
    <div v-if="chunk !== null" class="chunk-canvas-legend">
      <span class="chunk-canvas-legend-title">{{ t("oc.chunk.legend") }}</span>
      <span
        v-for="entry in legendEntries(chunk.palette)"
        :key="entry.name"
        class="chunk-canvas-legend-item"
      >
        <span
          class="chunk-canvas-legend-swatch"
          :style="{ backgroundColor: entry.color }"
        ></span>
        {{ t(`oc.tile.${entry.name}`) }}
      </span>
    </div>
  </div>
</template>

<style scoped>
.chunk-canvas {
  display: flex;
  flex-direction: column;
  gap: 8px;
  align-items: center;
}

.chunk-canvas-surface {
  border: 1px solid var(--oc-border);
  border-radius: 8px;
  background-color: var(--oc-field);
  cursor: crosshair;
  image-rendering: pixelated;
}

.chunk-canvas-empty {
  margin: 0;
  color: var(--oc-text-dim);
  font-size: 13px;
}

.chunk-canvas-legend {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 16px;
  justify-content: center;
  color: var(--oc-text-dim);
  font-size: 12px;
}

.chunk-canvas-legend-title {
  color: var(--oc-text);
}

.chunk-canvas-legend-item {
  display: inline-flex;
  gap: 4px;
  align-items: center;
}

.chunk-canvas-legend-swatch {
  display: inline-block;
  width: 10px;
  height: 10px;
  border: 1px solid var(--oc-border);
  border-radius: 2px;
}
</style>
