import { getChunk } from "../api/oc";
import { ApiError } from "../api/client";
import type { OcChunkView } from "../api/types";
import {
  CHUNK_FETCH_CONCURRENCY,
  CHUNK_KEEP_RANGE,
  CHUNK_MISS_RETRY_MS,
  CHUNK_TILES,
} from "./constants";
import { capsOfType } from "./registry";
import { ingestBuildings, ingestPortals } from "./state";
import { loadTexture, resolveTextureUrl, textureFailed } from "./textures";
import { rememberChunkTile } from "./mapTiles";

/**
 * 地形区块缓存：GET /public/oc/chunk → palette + indices（行主序 64×64）→ 每区块一张
 * 64×64 离屏 canvas（1 像素 1 瓦片），主画布 drawImage 放大贴图（imageSmoothing 关闭）。
 * 每格颜色按优先级：类型贴图的 1×1 平均色（paintChunk 时把贴图缩画到 1×1 canvas 读像素，
 * 浏览器缩放即平均，结果按类型名缓存，只算一次）→ renders[i].color（内容里写死的字符串）
 * → palette 名 + 本地兜底色表（旧契约无 renders 时）→ 未知色。贴图尚未加载完/加载失败/
 * 跨域污染 canvas 时走回退色，不抛错；贴图就绪后 refreshPendingMapColors()（雷达 200ms
 * 重画周期内限频调用）把已 ready 的区块离屏 canvas 重画一遍换上材质色。
 *
 * LRU 策略：prune() 按区块中心到相机视野的距离释放（> CHUNK_KEEP_RANGE 个区块外的
 * 条目丢弃，含离屏 canvas）；未生成区块（服务端 404）负缓存 CHUNK_MISS_RETRY_MS 后
 * 允许重试，WS chunk 就绪帧（onChunkReady）会立即清除负缓存并重新拉取；就绪帧到达时
 * 若同区块请求已在途则只记 readyPending 标记——该请求可能早于生成发出而 404，落地
 * 失败后立即重拉，避免视野里留一个区块大小的空洞（地图像被割裂）。
 */

/** palette 名 → 兜底填充色（对齐服务端 *_COLOR 常量；无贴图且无 renders 色时用） */
const TILE_COLORS: Record<string, string> = {
  water: "#3b6ea5",
  sand: "#d8c690",
  grass: "#5a9e4b",
  forest: "#2e7d32",
  hill: "#8a8f98",
  rock: "#6b6f76",
  road: "#5a5a5a",
};
const UNKNOWN_TILE_COLOR = "#333333";

/* ---------- 类型贴图 → 地图色（1×1 平均色） ---------- */

/**
 * palette 类型名 → 已算出的地图色缓存：string = 材质平均色；null = 已尝试且不可用
 * （注册表无 textureUrl / 贴图永久失败 / 采样时 canvas 被跨域污染），两者都不再重试；
 * Map 里没有键 = 尚未尝试。sampleMapColor 返回 undefined = 贴图加载中（本次暂走回退色）。
 */
const tileMapColors = new Map<string, string | null>();

/** 材质暂未就绪、本次 paintChunk 用了回退色的类型名：就绪后重画已 ready 区块 */
const pendingMapColorTypes = new Set<string>();

/** pending 探测限频（毫秒）：雷达 200ms 重画会高频调用，1s 探一次足够 */
const PENDING_CHECK_INTERVAL_MS = 1000;
let lastPendingCheckMs = 0;

/**
 * 类型贴图的 1×1 平均色（同步采样）：有 textureUrl 且 Image 已就绪 → 缩画到 1×1 canvas
 * 读像素（浏览器缩放自动平均，SVG 同样适用），结果缓存；跨域污染 canvas 导致
 * drawImage/getImageData 抛错时按不可用缓存（走回退色，不让地图崩掉）。无贴图 / 永久
 * 失败 → 缓存 null；贴图在途 → 记入 pending 集合并返回 undefined（调用方暂走回退色）。
 */
function sampleMapColor(typeName: string): string | null | undefined {
  const cached = tileMapColors.get(typeName);
  if (cached !== undefined) return cached;
  const textureUrl = capsOfType(typeName).textureUrl;
  if (textureUrl === undefined || textureUrl === "") {
    tileMapColors.set(typeName, null); // 无贴图类型：永久回退
    return null;
  }
  const url = resolveTextureUrl(textureUrl);
  const image = loadTexture(url);
  if (image === null) {
    if (textureFailed(url)) {
      tileMapColors.set(typeName, null); // 加载永久失败：不再重试
      return null;
    }
    pendingMapColorTypes.add(typeName); // 加载中：就绪后重画
    return undefined;
  }
  try {
    const canvas = document.createElement("canvas");
    canvas.width = 1;
    canvas.height = 1;
    const ctx = canvas.getContext("2d");
    if (ctx === null) {
      tileMapColors.set(typeName, null);
      return null;
    }
    ctx.drawImage(image, 0, 0, 1, 1);
    const { data } = ctx.getImageData(0, 0, 1, 1);
    const hex = (channel: number): string => channel.toString(16).padStart(2, "0");
    const color = `#${hex(data[0] ?? 0)}${hex(data[1] ?? 0)}${hex(data[2] ?? 0)}`;
    tileMapColors.set(typeName, color);
    return color;
  } catch {
    tileMapColors.set(typeName, null); // 跨域污染等安全错误：永久回退
    return null;
  }
}

/** 单条渲染指令的回退色：renders 色优先（服务端按 palette 类型下发），旧契约退色表 */
function fallbackColor(view: OcChunkView, paletteIndex: number, paletteName: string): string {
  const instruction = view.renders[paletteIndex];
  if (instruction !== undefined && instruction.type === "single-color") {
    return instruction.color;
  }
  return TILE_COLORS[paletteName] ?? UNKNOWN_TILE_COLOR;
}

/** palette 第 i 类的地图色：材质平均色优先，贴图未就绪/不可用时回退（见模块头注释） */
function mapColorOf(view: OcChunkView, paletteIndex: number): string {
  const paletteName = view.palette[paletteIndex] ?? "";
  const sampled = sampleMapColor(paletteName);
  if (typeof sampled === "string") return sampled;
  return fallbackColor(view, paletteIndex, paletteName);
}

/**
 * 材质就绪探测（失效机制）：pending 集合里的类型一旦能采样出结果（含判死）就清出，
 * 有进展时把全部已 ready 区块的离屏 canvas 重画一遍换上材质色（不做依赖追踪——区块
 * 数量有限，整体重画代价可接受）。雷达/旅行地图的重画周期内调用，内部 1s 限频。
 */
export function refreshPendingMapColors(nowMs: number): void {
  if (pendingMapColorTypes.size === 0) return;
  if (nowMs - lastPendingCheckMs < PENDING_CHECK_INTERVAL_MS) return;
  lastPendingCheckMs = nowMs;
  let changed = false;
  for (const typeName of [...pendingMapColorTypes]) {
    if (sampleMapColor(typeName) !== undefined) {
      pendingMapColorTypes.delete(typeName);
      changed = true;
    }
  }
  if (!changed) return;
  for (const entry of cache.values()) {
    if (entry.state === "ready" && entry.view !== null) {
      entry.canvas = paintChunk(entry.view);
      rememberChunkTile(entry.dimensionId, entry.cx, entry.cy, entry.canvas);
    }
  }
}

interface ChunkEntry {
  dimensionId: number;
  cx: number;
  cy: number;
  /** ready = 有视图与离屏画布；missing = 服务端尚未生成；loading = 在途/排队 */
  state: "loading" | "ready" | "missing";
  view: OcChunkView | null;
  canvas: HTMLCanvasElement | null;
  /** 最近一次被视野需要/请求的时间（LRU 与负缓存用） */
  lastTouch: number;
  /** missing 状态下的最早重试时刻 */
  retryAt: number;
  /** 已在请求队列排队（防重复入队） */
  queued: boolean;
  /** 在途期间收到 WS chunk 就绪帧（请求早于生成发出而 404 时，落地后立即重拉） */
  readyPending: boolean;
  /** 已就绪的区块收到就绪帧后的重拉在途标记（预览视图换成恢复后的完整视图） */
  refetch: boolean;
}

const cache = new Map<string, ChunkEntry>();
/** 在途请求去重 + 并发上限的简单队列 */
const pendingQueue: Array<{ dimensionId: number; cx: number; cy: number; at: number }> = [];
let inFlight = 0;

function key(dimensionId: number, cx: number, cy: number): string {
  return `${dimensionId}:${cx}:${cy}`;
}

/** 把区块视图渲染成 64×64 离屏画布（1px = 1 瓦片；取色统一走 mapColorOf，可重入——
 * 材质就绪后 refreshPendingMapColors 会拿原 view 重画） */
function paintChunk(view: OcChunkView): HTMLCanvasElement {
  const canvas = document.createElement("canvas");
  canvas.width = CHUNK_TILES;
  canvas.height = CHUNK_TILES;
  const ctx = canvas.getContext("2d");
  if (ctx === null) return canvas;
  // 每格颜色 = mapColorOf(palette 下标)：材质平均色 → renders[i].color → 兜底色表（统一
  // 覆盖新契约 renders 与旧契约 palette 两条路径）
  const colors = view.palette.map((_, i) => mapColorOf(view, i));
  for (let cell = 0; cell < view.indices.length; cell++) {
    const paletteIndex = view.indices[cell] ?? -1;
    ctx.fillStyle = colors[paletteIndex] ?? UNKNOWN_TILE_COLOR;
    ctx.fillRect(cell % CHUNK_TILES, Math.floor(cell / CHUNK_TILES), 1, 1);
  }
  return canvas;
}

function entryFor(dimensionId: number, cx: number, cy: number): ChunkEntry {
  const k = key(dimensionId, cx, cy);
  let entry = cache.get(k);
  if (entry === undefined) {
    entry = {
      dimensionId,
      cx,
      cy,
      state: "loading",
      view: null,
      canvas: null,
      lastTouch: 0,
      retryAt: 0,
      queued: false,
      readyPending: false,
      refetch: false,
    };
    cache.set(k, entry);
  }
  return entry;
}

async function fetchOne(entry: ChunkEntry, nowMs: number): Promise<void> {
  inFlight++;
  try {
    const view = await getChunk(entry.dimensionId, entry.cx, entry.cy);
    entry.view = view;
    entry.canvas = paintChunk(view);
    // 加载便保存：这块地形小图写进已探索地图记忆（同一块内容没变会按 hash 跳过）
    rememberChunkTile(entry.dimensionId, entry.cx, entry.cy, entry.canvas);
    entry.state = "ready";
    entry.retryAt = 0;
    entry.readyPending = false;
    entry.refetch = false;
    // 锚点落在本区块的传送门随视图入表（upsert；upsert 幂等，拆门走 portal-update remove 帧）
    // The chunk view carries the buildings already placed in this chunk: ingest them on every
    // fetch so the initial base and anything built while the client was away still appear.
    if (view.buildings !== undefined) ingestBuildings(view.buildings);
    if (view.portals !== undefined) ingestPortals(view.portals);
  } catch (error) {
    // 404/错误 = 服务端尚未生成该区块：负缓存等 WS chunk 就绪帧或超时重试
    entry.state = "missing";
    entry.retryAt = nowMs + CHUNK_MISS_RETRY_MS;
    if (!(error instanceof ApiError)) throw error;
  } finally {
    entry.queued = false;
    inFlight--;
    // 在途期间 WS 已宣布区块生成而本次请求失败（请求发出早于生成）：立即重拉，
    // 不等负缓存超时，否则视野里会留一个区块大小的空洞直到重试
    if (entry.state === "missing" && entry.readyPending) {
      entry.readyPending = false;
      entry.retryAt = 0;
      entry.queued = true;
      pendingQueue.push({ dimensionId: entry.dimensionId, cx: entry.cx, cy: entry.cy, at: nowMs });
      pump();
    }
  }
}

/** 泵队列：并发上限内把排队请求发出（队列条目可能已过时——被 prune 掉就直接丢） */
function pump(): void {
  while (inFlight < CHUNK_FETCH_CONCURRENCY && pendingQueue.length > 0) {
    const job = pendingQueue.shift();
    if (job === undefined) return;
    const entry = cache.get(key(job.dimensionId, job.cx, job.cy));
    if (entry === undefined || !entry.queued || (entry.state === "ready" && !entry.refetch)) continue;
    void fetchOne(entry, job.at).catch(() => undefined);
  }
}

/**
 * 视野驱动：确保 [minCx..maxCx]×[minCy..maxCy] 的区块已请求/在请求。
 * 每帧调用；命中 ready 的条目由 readyChunk() 取用贴图。
 */
export function ensureArea(
  dimensionId: number,
  minCx: number,
  maxCx: number,
  minCy: number,
  maxCy: number,
  nowMs: number,
): void {
  for (let cy = minCy; cy <= maxCy; cy++) {
    for (let cx = minCx; cx <= maxCx; cx++) {
      const entry = entryFor(dimensionId, cx, cy);
      entry.lastTouch = nowMs;
      if (entry.queued || entry.state === "ready") continue;
      if (entry.state === "missing" && nowMs < entry.retryAt) continue;
      entry.queued = true;
      entry.retryAt = 0;
      pendingQueue.push({ dimensionId, cx, cy, at: nowMs });
    }
  }
  pump();
}

/** ready 区块读取（贴图用） */
export function readyChunk(
  dimensionId: number,
  cx: number,
  cy: number,
): ChunkEntry | null {
  const entry = cache.get(key(dimensionId, cx, cy));
  return entry !== undefined && entry.state === "ready" ? entry : null;
}

/**
 * 某格地块的 tile-tag 注册名（建造预览逐格判定用）。区块未就绪、旧服务端没有 paletteTags、
 * 索引缺失时返回 null —— 调用方按“未知”渲染，不去猜这块地能不能建。
 */
export function tileTagsAt(
  dimensionId: number,
  tileX: number,
  tileY: number,
): string[] | null {
  const cx = Math.floor(tileX / CHUNK_TILES);
  const cy = Math.floor(tileY / CHUNK_TILES);
  const entry = cache.get(key(dimensionId, cx, cy));
  if (entry === undefined || entry.state !== "ready" || entry.view === null) return null;
  const view = entry.view;
  if (view.paletteTags === undefined || view.paletteTags.length !== view.palette.length) {
    return null;
  }
  const localX = tileX - cx * CHUNK_TILES;
  const localY = tileY - cy * CHUNK_TILES;
  if (localX < 0 || localX >= CHUNK_TILES || localY < 0 || localY >= CHUNK_TILES) {
    return null;
  }
  const paletteIndex = view.indices[localY * CHUNK_TILES + localX];
  if (
    paletteIndex === undefined ||
    paletteIndex < 0 ||
    paletteIndex >= view.paletteTags.length
  ) {
    return null;
  }
  const tags = view.paletteTags[paletteIndex];
  return Array.isArray(tags) ? tags : null;
}

/** WS chunk 就绪帧：清负缓存 + 立即重拉（服务端告知区块已生成） */
export function onChunkReady(dimensionId: number, cx: number, cy: number, nowMs: number): void {
  const entry = cache.get(key(dimensionId, cx, cy));
  if (entry === undefined) return;
  if (entry.state === "ready") {
    // 手里这块可能是恢复完成前的预览（没有建筑/单位）：服务端恢复完会再发一次就绪帧，
    // 重新拉一次换上完整视图。旧贴图留到新视图到达，不闪空
    if (!entry.refetch) {
      entry.refetch = true;
      entry.queued = true;
      pendingQueue.push({ dimensionId, cx, cy, at: nowMs });
      pump();
    }
    return;
  }
  if (entry.queued) {
    // 请求在途/在队：本次请求可能早于生成发出而 404，记标记让 fetchOne 落地失败时重拉
    entry.readyPending = true;
    return;
  }
  entry.state = "loading";
  entry.retryAt = 0;
  entry.lastTouch = nowMs;
  entry.queued = true;
  entry.readyPending = false;
  pendingQueue.push({ dimensionId, cx, cy, at: nowMs });
  pump();
}

/** LRU 释放：区块中心距相机视野 > CHUNK_KEEP_RANGE 个区块远的条目丢弃 */
export function prune(dimensionId: number, minCx: number, maxCx: number, minCy: number, maxCy: number): void {
  for (const [k, entry] of cache) {
    if (entry.dimensionId !== dimensionId) continue;
    const dx = entry.cx < minCx ? minCx - entry.cx : entry.cx > maxCx ? entry.cx - maxCx : 0;
    const dy = entry.cy < minCy ? minCy - entry.cy : entry.cy > maxCy ? entry.cy - maxCy : 0;
    if (dx > CHUNK_KEEP_RANGE || dy > CHUNK_KEEP_RANGE) {
      cache.delete(k);
    }
  }
}

/** 已知就绪区块的键列表（雷达图层用） */
export function readyKeys(dimensionId: number): Array<{ cx: number; cy: number }> {
  const out: Array<{ cx: number; cy: number }> = [];
  for (const entry of cache.values()) {
    if (entry.dimensionId === dimensionId && entry.state === "ready") {
      out.push({ cx: entry.cx, cy: entry.cy });
    }
  }
  return out;
}

/** 某维度的缓存规模（调试用） */
export function cacheSize(): number {
  return cache.size;
}

/** 登出 / 维度切换清理：只丢缓存与队列（在途请求的计数保留，防止并发上限被击穿） */
export function reset(): void {
  cache.clear();
  pendingQueue.length = 0;
}
