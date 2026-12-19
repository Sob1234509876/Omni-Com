/**
 * 位置插值：服务端离散推送的 (x, y) → 客户端连续显示坐标。
 * 每实体保存 serverPos 与 displayPos；rAF 循环里 displayPos 以约 0.15/帧@60fps 的
 * 系数指数趋近「serverPos + 速度外推」目标（速度按最后两次服务端位置估算，
 * 外推窗口截断，避免推送间隙漂移）。
 */

const APPROACH_PER_FRAME = 0.15; // 60fps 基准的每帧趋近系数
const FRAME_MS = 1000 / 60;
/** 速度外推窗口（毫秒）：服务端推送通常按 tick 节流，窗口盖住 1~2 个 tick */
const EXTRAPOLATE_MS = 250;
/** 最后一次服务端位置距今超过此值则认为已停止，速度归零 */
const VELOCITY_STALE_MS = 1500;
/**
 * 速度估算上限（瓦片/秒）：比最快的合法单位（每 100ms 一 tick 走 4/3 格 ≈ 13.3）
 * 略高。两次服务端位置偶尔会在几毫秒内先后入表（WS 帧 + REST 快照撞车、卡顿后
 * 一起送达），把一小段位移除以近乎零的间隔会估出每秒数百瓦的速度，外推目标直接
 * 飞过目的地、下一样本到达又指数拉回——画面上就是「冲过终点又飞回起点」。超限
 * 的速度一律压到上限，等下一次正常间隔的样本把速度修准。
 */
const MAX_INTERP_SPEED = 16;

interface InterpRecord {
  /** 服务端权威位置 */
  serverX: number;
  serverY: number;
  /** 客户端显示位置 */
  displayX: number;
  displayY: number;
  /** 速度估算（瓦片/秒） */
  vx: number;
  vy: number;
  /** 最近一次服务端位置到达时刻（毫秒，performance.now 基准） */
  lastAt: number;
}

const records = new Map<number, InterpRecord>();

/** 每帧趋近系数（beginFrame 按帧间隔算好，帧内所有实体共用） */
let frameK = APPROACH_PER_FRAME;
let lastFrameAt = 0;

/** rAF 循环每帧开头调用一次：按实际帧间隔算本帧趋近系数（帧率无关） */
export function beginFrame(nowMs: number): void {
  const dt = nowMs - lastFrameAt;
  lastFrameAt = nowMs;
  if (dt > 0 && dt < 1000) {
    // k = 1 - (1-0.15)^(dt/16.7)
    frameK = 1 - Math.pow(1 - APPROACH_PER_FRAME, dt / FRAME_MS);
  }
}

/** 实体首次出现：显示位置直接落在服务端位置（不做跨越半张地图的飞入动画） */
export function ensure(id: number, x: number, y: number, nowMs: number): void {
  if (records.has(id)) return;
  records.set(id, {
    serverX: x,
    serverY: y,
    displayX: x,
    displayY: y,
    vx: 0,
    vy: 0,
    lastAt: nowMs,
  });
}

/** 服务端新位置到达：更新速度估算（瓦片/秒），serverPos 前移 */
export function applyServer(id: number, x: number, y: number, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) {
    ensure(id, x, y, nowMs);
    return;
  }
  const dtSec = (nowMs - record.lastAt) / 1000;
  if (dtSec > 0.001) {
    let vx = (x - record.serverX) / dtSec;
    let vy = (y - record.serverY) / dtSec;
    const speed = Math.hypot(vx, vy);
    if (speed > MAX_INTERP_SPEED) {
      vx *= MAX_INTERP_SPEED / speed;
      vy *= MAX_INTERP_SPEED / speed;
    }
    record.vx = vx;
    record.vy = vy;
  }
  record.serverX = x;
  record.serverY = y;
  record.lastAt = nowMs;
}

/** rAF 每帧推进单个实体：displayPos 指数趋近（serverPos + 截断外推） */
export function tick(id: number, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) return;
  let targetX = record.serverX;
  let targetY = record.serverY;
  const sinceServer = nowMs - record.lastAt;
  if (sinceServer <= VELOCITY_STALE_MS) {
    const leadSec = Math.min(sinceServer, EXTRAPOLATE_MS) / 1000;
    targetX += record.vx * leadSec;
    targetY += record.vy * leadSec;
  } else {
    record.vx = 0;
    record.vy = 0;
  }
  record.displayX += (targetX - record.displayX) * frameK;
  record.displayY += (targetY - record.displayY) * frameK;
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
  lastFrameAt = 0;
  frameK = APPROACH_PER_FRAME;
}
