import { readJwtSub } from "../../../shared/auth/jwt";
import { currentBaseUrl } from "../api/client";
import { bootstrap } from "./state";

/**
 * 已探索地图记忆：把每个加载过的区块的 64×64 地形色小图（1px = 1 瓦片，就是 chunks.ts
 * paintChunk 画出来的那张）存进 IndexedDB；雷达/旅行地图在画实时区块之前先把这些已存图铺在
 * 底层，所以走过但当前没加载的区域仍能看到地形。只存地形颜色，实体/建筑/传送门/路标不烘焙
 * （它们会变；路标另有自己的存储）。
 *
 * 键 = 服务器 + 账号 + 世界（id/creationTime）+ 维度 + 区块坐标：换账号、换服务器、换世界
 * 互不串图，维度之间也分开。值是 { png: Blob, hash, savedAt }；另按前缀范围查当前维度的
 * 已存 key 列表（不需要单独索引表）。
 *
 * 写（加载便保存）：chunks.ts 在区块 canvas 画好/重画时调 rememberChunkTile → 先算像素
 * hash 去重 → 防抖批量 toBlob("image/png") → 一次事务写入 IndexedDB。同一块一次会话只写
 * 一次；材质平均色就绪触发重画后，hash 变了再覆盖一次。写失败（隐私模式 / 配额满 / 无
 * IndexedDB）一律静默，地图退回纯实时绘制。
 *
 * 读：rememberedTile(dimensionId, cx, cy) 查内存 LRU（ImageBitmap），没有就异步从库里取，
 * 下一帧（雷达/旅行地图 200ms 重画）自然出现；请求有排队上限与并发上限，拉很远的旅行地图也
 * 不会一次把库读爆。解码后的图块按最多 MAX_CACHED_TILES 块保留，超出按最近最少使用淘汰。
 *
 * 清空：clearSavedMapTiles() 删当前账号+服务器+世界（所有维度）的已存图并丢内存缓存；旅行
 * 地图侧栏有入口。世界重置/地形大改后如果还有旧图残留，用它清掉即可。
 */

const DB_NAME = "oc-map-tiles";
const DB_VERSION = 1;
const STORE = "tiles";
/** 解码后的图块内存上限（每块 64×64，约 16KB） */
const MAX_CACHED_TILES = 1024;
/** 待读取队列上限：可见区块很多时限制一次排队的读取量，避免把 IndexedDB 打爆 */
const MAX_PENDING_LOADS = 256;
const LOAD_CONCURRENCY = 6;
const SAVE_DEBOUNCE_MS = 500;

interface TileRecord {
  png: Blob;
  hash: number;
  savedAt: number;
}

interface CachedTile {
  image: CanvasImageSource;
  hash: number;
}

interface PendingSave {
  key: string;
  scope: string;
  dimensionId: number;
  cx: number;
  cy: number;
  canvas: HTMLCanvasElement;
  hash: number;
}

interface LoadRequest {
  key: string;
  dimensionId: number;
  cx: number;
  cy: number;
  generation: number;
}

/* ---------- 作用域 / 键 ---------- */

let currentScope: string | null = null;

/** 当前账号在本浏览器里的地图记忆作用域：服务器 + 账号 + 世界 */
function computeScope(): string {
  const base = currentBaseUrl() || window.location.origin;
  const account = readJwtSub() ?? "public";
  const world = bootstrap.value?.world;
  const worldKey = world === null || world === undefined ? "noworld" : `${world.id}:${world.creationTime}`;
  return `${base}|${account}|${worldKey}`;
}

function tileKey(scope: string, dimensionId: number, cx: number, cy: number): string {
  return `${scope}|${dimensionId}|${cx},${cy}`;
}

function tilePrefix(scope: string, dimensionId: number): string {
  return `${scope}|${dimensionId}|`;
}

function indexKey(scope: string, dimensionId: number): string {
  return `${scope}|${dimensionId}`;
}

/* ---------- 内存状态 ---------- */

/** 已解码图块（Map 的插入顺序就是 LRU 顺序） */
const cache = new Map<string, CachedTile>();
/** 当前作用域下各维度已存图块的 key 集合（key 含作用域，这里直接用完整 key） */
const knownByDimension = new Map<number, Set<string>>();
const indexLoaded = new Set<number>();
/** 复合键，避免旧作用域的异步索引请求 finally 误删新作用域的加载标记 */
const indexLoading = new Set<string>();
/** 正在读取（队列里/在途）的图块 key */
const loading = new Set<string>();
const loadQueue: LoadRequest[] = [];
let activeLoads = 0;
/** 本次会话里已知的已保存 hash（读到的或写成功的），用于跳过没变化的重复写 */
const savedHashes = new Map<string, number>();
/** 待写图块（同一 key 只留最新一张 canvas） */
const dirty = new Map<string, PendingSave>();
let flushTimer: number | null = null;
let flushing = false;
/** 作用域切换 / 清空时递增；在途读取与待写入批次据此丢弃过期结果 */
let generation = 0;

/**
 * 取当前作用域；如果账号 / 服务器 / 世界变了，清掉只属于旧作用域的内存状态。
 * 还没写完的 dirty 条目自带旧作用域的 key，会照常写进旧作用域（不会写错到新账号上）。
 */
function ensureScope(): string {
  const scope = computeScope();
  if (scope !== currentScope) {
    currentScope = scope;
    for (const tile of cache.values()) disposeImage(tile.image);
    cache.clear();
    knownByDimension.clear();
    indexLoaded.clear();
    indexLoading.clear();
    savedHashes.clear();
    generation++;
    for (const item of loadQueue) loading.delete(item.key);
    loadQueue.length = 0;
  }
  return scope;
}

/* ---------- IndexedDB ---------- */

let dbPromise: Promise<IDBDatabase | null> | null = null;

function openDb(): Promise<IDBDatabase | null> {
  if (dbPromise !== null) return dbPromise;
  dbPromise = new Promise((resolve) => {
    if (typeof indexedDB === "undefined") {
      resolve(null);
      return;
    }
    let request: IDBOpenDBRequest;
    try {
      request = indexedDB.open(DB_NAME, DB_VERSION);
    } catch {
      resolve(null);
      return;
    }
    request.onupgradeneeded = () => {
      const db = request.result;
      if (!db.objectStoreNames.contains(STORE)) db.createObjectStore(STORE);
    };
    request.onsuccess = () => {
      const db = request.result;
      db.onversionchange = () => {
        db.close();
        dbPromise = null;
      };
      resolve(db);
    };
    request.onerror = () => resolve(null);
    request.onblocked = () => resolve(null);
  });
  return dbPromise;
}

function requestResult<T>(request: IDBRequest<T>): Promise<T> {
  return new Promise((resolve, reject) => {
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error ?? new Error("indexeddb request failed"));
  });
}

function transactionDone(tx: IDBTransaction): Promise<void> {
  return new Promise((resolve, reject) => {
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error ?? new Error("indexeddb transaction failed"));
    tx.onabort = () => reject(tx.error ?? new Error("indexeddb transaction aborted"));
  });
}

/* ---------- 解码 / 缓存 ---------- */

function disposeImage(image: CanvasImageSource): void {
  if (typeof ImageBitmap !== "undefined" && image instanceof ImageBitmap) image.close();
}

async function decodeTile(png: Blob): Promise<CanvasImageSource> {
  if (typeof createImageBitmap === "function") return await createImageBitmap(png);
  const url = URL.createObjectURL(png);
  try {
    const image = new Image();
    image.src = url;
    await image.decode();
    return image;
  } finally {
    URL.revokeObjectURL(url);
  }
}

function addCachedTile(key: string, image: CanvasImageSource, hash: number): void {
  const old = cache.get(key);
  if (old !== undefined) {
    cache.delete(key);
    disposeImage(old.image);
  }
  cache.set(key, { image, hash });
  while (cache.size > MAX_CACHED_TILES) {
    const first = cache.keys().next();
    if (first.done === true) break;
    const evicted = cache.get(first.value);
    cache.delete(first.value);
    if (evicted !== undefined) disposeImage(evicted.image);
  }
}

/* ---------- 读：索引 + 按需加载 ---------- */

/** 加载某维度在当前作用域下的已保存 key 列表（每个维度一次） */
function ensureIndex(dimensionId: number): void {
  const scope = ensureScope();
  const composite = indexKey(scope, dimensionId);
  if (indexLoaded.has(dimensionId) || indexLoading.has(composite)) return;
  indexLoading.add(composite);
  const myGeneration = generation;
  void (async () => {
    try {
      const db = await openDb();
      if (db === null) {
        if (myGeneration === generation && currentScope === scope) {
          knownByDimension.set(dimensionId, new Set());
          indexLoaded.add(dimensionId);
        }
        return;
      }
      const prefix = tilePrefix(scope, dimensionId);
      const keys = await requestResult(
        db
          .transaction(STORE, "readonly")
          .objectStore(STORE)
          .getAllKeys(IDBKeyRange.bound(prefix, prefix + "\uffff")),
      );
      if (myGeneration !== generation || currentScope !== scope) return;
      // Merge anything saved while the key query was in flight so a freshly saved tile cannot
      // be missed by the index snapshot taken just before its write landed.
      const merged = new Set(knownByDimension.get(dimensionId) ?? []);
      for (const key of keys) {
        if (typeof key === "string") merged.add(key);
      }
      knownByDimension.set(dimensionId, merged);
      indexLoaded.add(dimensionId);
    } catch {
      if (myGeneration === generation && currentScope === scope) {
        knownByDimension.set(dimensionId, new Set(knownByDimension.get(dimensionId) ?? []));
        indexLoaded.add(dimensionId);
      }
    } finally {
      indexLoading.delete(composite);
    }
  })();
}

/**
 * 取一块已存地图（当前维度、当前作用域）：命中内存缓存直接返回；否则如果库里有这块就排入
 * 异步读取队列并返回 null（调用方这一帧先不画，下一帧再来）。不在库里返回 null 且不重试。
 */
export function rememberedTile(dimensionId: number, cx: number, cy: number): CanvasImageSource | null {
  const scope = ensureScope();
  const key = tileKey(scope, dimensionId, cx, cy);
  const hit = cache.get(key);
  if (hit !== undefined) {
    // LRU：命中移到最新
    cache.delete(key);
    cache.set(key, hit);
    return hit.image;
  }
  ensureIndex(dimensionId);
  const known = knownByDimension.get(dimensionId);
  if (
    known !== undefined &&
    known.has(key) &&
    !loading.has(key) &&
    loadQueue.length < MAX_PENDING_LOADS
  ) {
    loading.add(key);
    loadQueue.push({ key, dimensionId, cx, cy, generation });
    pumpLoads();
  }
  return null;
}

function pumpLoads(): void {
  while (activeLoads < LOAD_CONCURRENCY && loadQueue.length > 0) {
    const item = loadQueue.shift();
    if (item === undefined) return;
    activeLoads++;
    void loadTile(item);
  }
}

async function loadTile(item: LoadRequest): Promise<void> {
  try {
    const db = await openDb();
    if (db === null) return;
    const record = await requestResult<TileRecord | undefined>(
      db.transaction(STORE, "readonly").objectStore(STORE).get(item.key),
    );
    if (item.generation !== generation) return;
    if (record === undefined || !(record.png instanceof Blob)) {
      knownByDimension.get(item.dimensionId)?.delete(item.key);
      return;
    }
    const image = await decodeTile(record.png);
    if (item.generation !== generation) {
      disposeImage(image);
      return;
    }
    if (typeof record.hash === "number") savedHashes.set(item.key, record.hash);
    addCachedTile(item.key, image, typeof record.hash === "number" ? record.hash : 0);
  } catch {
    // 读取/解码失败：本次会话不再为这块反复排队
    if (item.generation === generation) knownByDimension.get(item.dimensionId)?.delete(item.key);
  } finally {
    loading.delete(item.key);
    activeLoads--;
    pumpLoads();
  }
}

/* ---------- 写：加载便保存 ---------- */

function hashCanvas(canvas: HTMLCanvasElement): number {
  try {
    const ctx = canvas.getContext("2d");
    if (ctx === null) return 0;
    const { data } = ctx.getImageData(0, 0, canvas.width, canvas.height);
    let hash = 0x811c9dc5;
    for (let i = 0; i < data.length; i += 4) {
      hash ^= data[i] ?? 0;
      hash = Math.imul(hash, 0x01000193);
      hash ^= data[i + 1] ?? 0;
      hash = Math.imul(hash, 0x01000193);
      hash ^= data[i + 2] ?? 0;
      hash = Math.imul(hash, 0x01000193);
      hash ^= data[i + 3] ?? 0;
      hash = Math.imul(hash, 0x01000193);
    }
    return hash >>> 0;
  } catch {
    return 0;
  }
}

function canvasToPng(canvas: HTMLCanvasElement): Promise<Blob | null> {
  return new Promise((resolve) => {
    try {
      canvas.toBlob((blob) => resolve(blob), "image/png");
    } catch {
      resolve(null);
    }
  });
}

function scheduleFlush(): void {
  if (flushTimer !== null) return;
  flushTimer = window.setTimeout(() => {
    flushTimer = null;
    void flushDirty();
  }, SAVE_DEBOUNCE_MS);
}

/**
 * chunks.ts 在区块 canvas 画好/重画后调用：把这块地形小图存入地图记忆。
 * 像素 hash 没变（例如区块重拉但地形没变）就跳过；同一 key 在待写队列里只留最新一张。
 */
export function rememberChunkTile(
  dimensionId: number,
  cx: number,
  cy: number,
  canvas: HTMLCanvasElement,
): void {
  // 世界引导完成前（相机还停在默认原点、avatar 未落位）的临时区块不记：那时作用域里的
  // 世界标识还没定（noworld），记下来只会变成永远用不到、清空也清不掉的孤儿图。
  if (bootstrap.value === null) return;
  const scope = ensureScope();
  const key = tileKey(scope, dimensionId, cx, cy);
  const hash = hashCanvas(canvas);
  if (savedHashes.get(key) === hash) return;
  const pending = dirty.get(key);
  if (pending !== undefined && pending.hash === hash) return;
  dirty.set(key, { key, scope, dimensionId, cx, cy, canvas, hash });
  scheduleFlush();
}

async function flushDirty(): Promise<void> {
  if (flushing) {
    scheduleFlush();
    return;
  }
  if (dirty.size === 0) return;
  flushing = true;
  const myGeneration = generation;
  const entries = [...dirty.values()];
  dirty.clear();
  try {
    const encoded: Array<{ entry: PendingSave; record: TileRecord }> = [];
    for (const entry of entries) {
      const png = await canvasToPng(entry.canvas);
      if (png !== null) {
        encoded.push({ entry, record: { png, hash: entry.hash, savedAt: Date.now() } });
      }
    }
    if (encoded.length === 0 || myGeneration !== generation) return;
    const db = await openDb();
    if (db === null || myGeneration !== generation) return;
    const tx = db.transaction(STORE, "readwrite");
    const store = tx.objectStore(STORE);
    for (const item of encoded) store.put(item.record, item.entry.key);
    await transactionDone(tx);
    for (const item of encoded) {
      const { key, scope, dimensionId, hash } = item.entry;
      savedHashes.set(key, hash);
      if (scope === currentScope) {
        // Register the tile immediately (even while the index query is still in flight): the
        // index completion merges this set, so a tile saved before the snapshot cannot vanish.
        let known = knownByDimension.get(dimensionId);
        if (known === undefined) {
          known = new Set();
          knownByDimension.set(dimensionId, known);
        }
        known.add(key);
      }
    }
  } catch {
    // 配额满 / 隐私模式 / 库被关：丢这一批；实时地图照常工作，下次重画还会再入队
  } finally {
    flushing = false;
    if (dirty.size > 0) scheduleFlush();
  }
}

/* ---------- 清空 ---------- */

/**
 * 清空当前账号 + 服务器 + 世界（所有维度）的已保存地图，返回删掉的图块数。
 * 内存缓存/索引/待写队列同步清掉；在途读取与已编码的待写批次因 generation 变化而作废。
 * 已加载区块仍在实时地图上显示，重新加载/重画时又会重新写入（这是新一次探索）。
 */
export async function clearSavedMapTiles(): Promise<number> {
  const scope = ensureScope();
  generation++;
  for (const [key, entry] of dirty) {
    if (entry.scope === scope) dirty.delete(key);
  }
  for (const item of loadQueue) loading.delete(item.key);
  loadQueue.length = 0;
  for (const tile of cache.values()) disposeImage(tile.image);
  cache.clear();
  knownByDimension.clear();
  indexLoaded.clear();
  indexLoading.clear();
  savedHashes.clear();
  try {
    const db = await openDb();
    if (db === null) return 0;
    const prefix = `${scope}|`;
    const keys = await requestResult(
      db
        .transaction(STORE, "readonly")
        .objectStore(STORE)
        .getAllKeys(IDBKeyRange.bound(prefix, prefix + "\uffff")),
    );
    if (keys.length === 0) return 0;
    const tx = db.transaction(STORE, "readwrite");
    const store = tx.objectStore(STORE);
    for (const key of keys) store.delete(key);
    await transactionDone(tx);
    return keys.length;
  } catch {
    return 0;
  }
}

// 关页/切后台时尽量把待写的地图图块刷出去（尽力而为：浏览器可能在异步编码完成前结束页面）
if (typeof window !== "undefined" && typeof document !== "undefined") {
  window.addEventListener("pagehide", () => {
    void flushDirty();
  });
  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState === "hidden") void flushDirty();
  });
}
