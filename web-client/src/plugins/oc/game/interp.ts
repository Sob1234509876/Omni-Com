/**
 * 位置同步的唯一落点（无模拟：不预测、不校准、不估算速度）。
 *
 * 服务端每 100ms 把位置/朝向变化的实体 id 并进 entity-changed 帧，客户端批量拉回绝对行，
 * 经 state.applyChange → 这里的 applyServer / applyRotation / applyTurret 写入。当前策略是
 * 「关键帧式匀速直线滑动」：每个服务端样本是一帧关键帧，显示值从上一关键帧沿直线、
 * 以恒定速度滑到新关键帧，时长 = 一个服务端 tick（SLIDE_MS），与两帧关键帧的标称间隔相同，
 * 于是样本按节奏到达时显示位置恰好匀速前进。
 *
 * 记录里把「服务端权威值（serverX/serverY/Facing.server）」与「显示值（displayX/displayY/
 * Facing.display）」分开存，滑动段另存起止点：以后要换成别的平滑（缓动、滞后插值、
 * 预测），只改这个文件，调用点（displayOf/rotOf/turretOf）不必改动。
 */

/** 一个滑动段的时长（毫秒）= 服务端 tick 间隔；子弹的关键帧滑动复用同一个节奏 */
export const SLIDE_MS = 100;
/** 位移超过这个瓦数不滑（传送门、重生、首次落位）：直接吸附 */
const SNAP_TILES = 12;

/** 一段匀速直线滑动：display 在 [startAt, startAt + durationMs] 内从 from 走到 to */
interface Slide {
  from: number;
  to: number;
  startAt: number;
}

/** 滑动进度 0 → 1（超出时长停在终点） */
function slideT(slide: Slide, nowMs: number): number {
  return Math.min(Math.max((nowMs - slide.startAt) / SLIDE_MS, 0), 1);
}

/** ±0.5 圈的最短角差（跨 0/1 边界回绕） */
function shortestTurnDelta(from: number, to: number): number {
  let delta = (to - from) % 1;
  if (delta > 0.5) delta -= 1;
  else if (delta < -0.5) delta += 1;
  return delta;
}

/** 单个朝向（圈；车体与炮塔共用）：沿最短弧匀速转到权威值 */
interface Facing {
  server: number;
  display: number;
  from: number;
  delta: number;
  slide: Slide;
}

interface InterpRecord {
  /** 服务端权威位置 */
  serverX: number;
  serverY: number;
  /** 客户端显示位置 */
  displayX: number;
  displayY: number;
  /** 最近一次服务端位置到达时刻（毫秒，performance.now 基准） */
  lastAt: number;
  /** 位置滑动段（x / y 各一条，共用起止时刻） */
  slideX: Slide;
  slideY: Slide;
  /** 车体朝向 */
  body: Facing;
  /** 炮塔朝向（首门炮）；无炮塔 = null */
  turret: Facing | null;
  /** 记录刚建立、尚未吃到首个位置样本：首个样本直接落位（不从 ensure 的占位值滑过来） */
  fresh: boolean;
  /** 车体尚未吃到首个朝向样本：同样直接落位（位置与朝向样本分两次到，各记各的） */
  bodyFresh: boolean;
}

function newFacing(nowMs: number): Facing {
  return { server: 0, display: 0, from: 0, delta: 0, slide: { from: 0, to: 0, startAt: nowMs } };
}

/** 朝向落到权威值上，不起滑动段 */
function landFacing(facing: Facing, rotation: number): void {
  const value = wrap01(rotation);
  facing.server = value;
  facing.display = value;
  facing.from = value;
  facing.delta = 0;
}

/** 新的权威朝向：从当前显示值沿最短弧匀速滑过去 */
function slideFacing(facing: Facing, rotation: number, nowMs: number): void {
  if (facing.server === wrap01(rotation)) return;
  facing.server = wrap01(rotation);
  facing.from = facing.display;
  facing.delta = shortestTurnDelta(facing.from, facing.server);
  facing.slide = { from: 0, to: 0, startAt: nowMs };
}

function wrap01(value: number): number {
  const v = value % 1;
  return v < 0 ? v + 1 : v;
}

const records = new Map<number, InterpRecord>();

/** 实体首次出现：记录直接落在服务端位置（已有记录不动） */
export function ensure(id: number, x: number, y: number, nowMs: number): void {
  if (records.has(id)) return;
  records.set(id, {
    serverX: x,
    serverY: y,
    displayX: x,
    displayY: y,
    lastAt: nowMs,
    slideX: { from: x, to: x, startAt: nowMs },
    slideY: { from: y, to: y, startAt: nowMs },
    body: newFacing(nowMs),
    turret: null,
    fresh: true,
    bodyFresh: true,
  });
}

/** 车体绝对朝向（全量行 rotation）：从当前显示朝向沿最短弧匀速转到新值 */
export function applyRotation(id: number, rotation: number, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) return;
  if (record.bodyFresh) {
    record.bodyFresh = false;
    landFacing(record.body, rotation);
    return;
  }
  slideFacing(record.body, rotation, nowMs);
}

/** 炮塔绝对朝向（全量行 turretRotation）：null = 无炮塔，丢弃炮塔记录 */
export function applyTurret(id: number, rotation: number | null | undefined, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) return;
  if (rotation === null || rotation === undefined) {
    record.turret = null;
    return;
  }
  if (record.turret === null) {
    record.turret = newFacing(nowMs);
    landFacing(record.turret, rotation);
    return;
  }
  slideFacing(record.turret, rotation, nowMs);
}

/** 车体显示朝向；记录缺失返回 null（调用方回退 entity.rotation） */
export function rotOf(id: number): number | null {
  const record = records.get(id);
  if (record === undefined) return null;
  return record.body.display;
}

/** 炮塔显示朝向（圈）；无记录/无炮塔 = null（调用方回退 entity.turretRotation 或不画） */
export function turretOf(id: number): number | null {
  const record = records.get(id);
  if (record === undefined || record.turret === null) return null;
  return record.turret.display;
}

/** 服务端新位置到达：从当前显示位置匀速直线滑到新位置（时长一个 tick；大跳变吸附） */
export function applyServer(id: number, x: number, y: number, nowMs: number): void {
  let record = records.get(id);
  if (record === undefined) {
    ensure(id, x, y, nowMs);
    record = records.get(id);
    if (record === undefined) return;
  }
  // 同一位置的重复样本（另一条通道的同一行）不打断进行中的滑动：重起一段会把剩余路程
  // 再摊满一个 tick，表现为周期性的顿挫。
  if (!record.fresh && record.serverX === x && record.serverY === y) return;
  record.serverX = x;
  record.serverY = y;
  record.lastAt = nowMs;

  const snap = record.fresh || Math.hypot(x - record.displayX, y - record.displayY) > SNAP_TILES;
  record.fresh = false;
  if (snap) {
    // 大跳变时朝向一并对齐权威值（首帧的朝向由 applyRotation 自己落位）
    if (!record.bodyFresh) landFacing(record.body, record.body.server);
    if (record.turret !== null) landFacing(record.turret, record.turret.server);
  }
  record.slideX = { from: snap ? x : record.displayX, to: x, startAt: nowMs };
  record.slideY = { from: snap ? y : record.displayY, to: y, startAt: nowMs };
}

/** rAF 每帧推进单个实体：位置与朝向各自的滑动段按时间取值 */
export function tick(id: number, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) return;
  record.lastAt = nowMs;

  record.displayX = record.slideX.from + (record.slideX.to - record.slideX.from) * slideT(record.slideX, nowMs);
  record.displayY = record.slideY.from + (record.slideY.to - record.slideY.from) * slideT(record.slideY, nowMs);
  const bodyT = slideT(record.body.slide, nowMs);
  record.body.display = wrap01(record.body.from + record.body.delta * bodyT);
  if (record.turret !== null) {
    const turret = record.turret;
    turret.display = wrap01(turret.from + turret.delta * slideT(turret.slide, nowMs));
  }
}

/** 显示坐标读取；记录缺失时返回 null（调用方回退服务端坐标） */
export function displayOf(id: number): { x: number; y: number } | null {
  const record = records.get(id);
  if (record === undefined) return null;
  return { x: record.displayX, y: record.displayY };
}

/** 实体删除时清记录，防 Map 无界增长 */
export function drop(id: number): void {
  records.delete(id);
}

/** 维度切换 / 登出时整体重置 */
export function reset(): void {
  records.clear();
}
