import { getChunk } from "../api/oc";
import { ApiError } from "../api/client";
import type { OcChunkView } from "../api/types";
import {
  CHUNK_FETCH_CONCURRENCY,
  CHUNK_KEEP_RANGE,
  CHUNK_MISS_RETRY_MS,
  CHUNK_TILES,
} from "./constants";
import { ingestBuildings, ingestPortals } from "./state";

/**
 * 地形区块缓存：GET /public/oc/chunk → palette + indices（行主序 64×64）→ 每区块一张
 * 64×64 离屏 canvas（1 像素 1 瓦片，主色取 renders[i].color，旧服务端无 renders 时
 * 回退 palette 名 + 本地兜底色表），主画布 drawImage 放大贴图（imageSmoothing 关闭）。
 *
 * LRU 策略：prune() 按区块中心到相机视野的距离释放（> CHUNK_KEEP_RANGE 个区块外的
 * 条目丢弃，含离屏 canvas）；未生成区块（服务端 404）负缓存 CHUNK_MISS_RETRY_MS 后
 * 允许重试，WS chunk 就绪帧（onChunkReady）会立即清除负缓存并重新拉取；就绪帧到达时
 * 若同区块请求已在途则只记 readyPending 标记——该请求可能早于生成发出而 404，落地
 * 失败后立即重拉，避免视野里留一个区块大小的空洞（地图像被割裂）。
 */

/** palette 名 → 兜底填充色（对齐服务端 *_COLOR 常量；仅旧契约无 renders 时用） */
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

/** renders 主路径有效性（与 ChunkCanvas 同款判定） */
function rendersValid(view: OcChunkView): boolean {
  return Array.isArray(view.renders) && view.renders.length === view.palette.length;
}

/** 把区块视图渲染成 64×64 离屏画布（1px = 1 瓦片） */
function paintChunk(view: OcChunkView): HTMLCanvasElement {
  const canvas = document.createElement("canvas");
  canvas.width = CHUNK_TILES;
  canvas.height = CHUNK_TILES;
  const ctx = canvas.getContext("2d");
  if (ctx === null) return canvas;
  if (rendersValid(view)) {
    // 主路径：renders[i] 与 palette[i] 一一对应，每格颜色 = renders[indices[cell]].color
    const colors = view.palette.map((_, i) => {
      const instruction = view.renders[i];
      if (instruction === undefined) return UNKNOWN_TILE_COLOR;
      return instruction.type === "single-color"
        ? instruction.color
        : (TILE_COLORS[view.palette[i] ?? ""] ?? UNKNOWN_TILE_COLOR);
    });
    for (let cell = 0; cell < view.indices.length; cell++) {
      const paletteIndex = view.indices[cell] ?? -1;
      ctx.fillStyle = colors[paletteIndex] ?? UNKNOWN_TILE_COLOR;
      ctx.fillRect(cell % CHUNK_TILES, Math.floor(cell / CHUNK_TILES), 1, 1);
    }
  } else {
    // 兜底路径（renders 缺失或长度不符的旧契约回退）
    for (let cell = 0; cell < view.indices.length; cell++) {
      const name = view.palette[view.indices[cell] ?? -1];
      ctx.fillStyle = TILE_COLORS[name ?? ""] ?? UNKNOWN_TILE_COLOR;
      ctx.fillRect(cell % CHUNK_TILES, Math.floor(cell / CHUNK_TILES), 1, 1);
    }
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
