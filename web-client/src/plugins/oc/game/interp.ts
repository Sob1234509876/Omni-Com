/**
 * 位置插值 + 运动学预测：服务端离散推送的 (x, y) → 客户端连续显示坐标。
 * 双路径并存，displayPos 对两条路径的目标做同一指数趋近（渲染平滑层不变）：
 * - 预测路径（registry 下发该类型运动学参数 + 当前移动订单目标时启用）：按服务端
 *   OcEngineMovementSystem 的运动学模型逐帧本地积分 pred 位置——desired =
 *   min(maxSpeed, √(2·decel·distance))（decel ≤ 0 无制动，desired = maxSpeed），
 *   accel/decel 以 tick 为单位按帧折算，步长 min(速度×tick 数, 剩余距离)，到达半径
 *   0.25（与服端 WAYPOINT_RADIUS 对齐）。预测不含地形滑动，采样期漂移由每次服务端
 *   样本的校准收敛（>12 瓦硬吸附并清目标，否则向服务端收敛一半）。
 * - 观测路径（回退）：无运动学或无目标时按最后两次服务端位置差估算速度外推（16 瓦/秒
 *   钳制、250ms 外推窗、1.5s 失速），原逻辑原样保留。
 */

import { PREDICTION_ARRIVAL_RADIUS, TELEPORT_SNAP_TILES } from "./constants";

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
 * 的速度一律压到上限，等下一次正常间隔的样本把速度修准。（预测路径不需要它：
 * predSpeed 被注册表的 maxSpeed 天然封顶。）
 */
const MAX_INTERP_SPEED = 16;

/** 服务端 tick 周期（秒）：运动学参数以 tick 为单位，帧模拟按 dt/TICK_SEC 折算 tick 数 */
const TICK_SEC = 0.1;
/** 单帧预测推进的时间上限（秒）：后台标签页回来 dt 巨大，钳住避免预测瞬移（校准会接管） */
const MAX_PREDICT_SEC = 0.5;
/** 预测速度的积分下限（瓦/tick），与服端 MOVEMENT_EPSILON 同量级 */
const PRED_SPEED_EPSILON = 1e-4;

/** 实体运动学参数（服务端注册表下发的原值：瓦/tick，加速度为瓦/tick²） */
export interface Kinematics {
  maxSpeed: number;
  accelerationSpeed: number;
  decelerationSpeed: number;
}

interface InterpRecord {
  /** 服务端权威位置 */
  serverX: number;
  serverY: number;
  /** 客户端显示位置 */
  displayX: number;
  displayY: number;
  /** 速度估算（瓦片/秒，观测回退路径用） */
  vx: number;
  vy: number;
  /** 最近一次服务端位置到达时刻（毫秒，performance.now 基准） */
  lastAt: number;
  /** 运动学参数（registry 命中时设置；null = 纯观测回退） */
  kinematics: Kinematics | null;
  /** 预测位置（瓦）：预测路径的权威本地位置 */
  predX: number;
  predY: number;
  /** 预测速度（瓦/tick，与服务端 OcEngineMovementSystem 同单位） */
  predSpeed: number;
  /** 预测目标（当前移动订单终点，瓦片中心坐标；null = 无订单/已到达） */
  predTargetX: number | null;
  predTargetY: number | null;
  /** 上一次预测推进时刻（毫秒），帧 dt 与校准都以它为基准 */
  lastPredAt: number;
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

/** 实体首次出现：显示/预测位置直接落在服务端位置（不做跨越半张地图的飞入动画） */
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
    kinematics: null,
    predX: x,
    predY: y,
    predSpeed: 0,
    predTargetX: null,
    predTargetY: null,
    lastPredAt: nowMs,
  });
}

/** 服务端新位置到达：更新速度估算（瓦片/秒），serverPos 前移；随后做预测校准 */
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

  // 预测校准（仅预测路径）：100ms 采样期的模型漂移上界 ≈ maxSpeed×1 tick（≪1 瓦），
  // 向服务端收敛一半足够贴住；>12 瓦说明预测已不可信（传送/战斗拖拽/目标突变），硬
  // 吸附到服务端位置并清目标（与 state.ts 的传送吸附同阈值），等下一个订单帧重设。
  if (record.kinematics !== null) {
    const error = Math.hypot(x - record.predX, y - record.predY);
    if (error > TELEPORT_SNAP_TILES) {
      record.predX = x;
      record.predY = y;
      record.predSpeed = 0;
      record.predTargetX = null;
      record.predTargetY = null;
    } else {
      record.predX += (x - record.predX) * 0.5;
      record.predY += (y - record.predY) * 0.5;
    }
    record.lastPredAt = nowMs;
  }
}

/** 设置实体的运动学参数（registry.entityKinematics 的结果；无参数不调用 = 观测回退） */
export function setKinematics(id: number, kinematics: Kinematics): void {
  const record = records.get(id);
  if (record === undefined) return;
  record.kinematics = kinematics;
}

/**
 * 设置/清除预测目标（当前移动订单的终点，瓦片中心坐标；null 入参 = 清除）。清除后
 * pred 减速停住并随校准贴回服务端位置；目标只在有运动学参数时被 tick 消费。
 */
export function setTarget(id: number, x: number | null, y: number | null): void {
  const record = records.get(id);
  if (record === undefined) return;
  record.predTargetX = x;
  record.predTargetY = y;
}

/** rAF 每帧推进单个实体：预测路径积分 pred，观测路径外推 server；displayPos 指数趋近 */
export function tick(id: number, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) return;
  let targetX = record.serverX;
  let targetY = record.serverY;
  if (
    record.kinematics !== null &&
    record.predTargetX !== null &&
    record.predTargetY !== null
  ) {
    // 预测路径：本地按服务端运动模型推进 pred，显示目标 = pred
    advancePrediction(record, nowMs);
    targetX = record.predX;
    targetY = record.predY;
  } else if (record.kinematics !== null) {
    // 有运动学无目标（到达/无订单）：服务端侧静止，pred 贴住服务端位置
    record.predX = record.serverX;
    record.predY = record.serverY;
    record.predSpeed = 0;
    record.lastPredAt = nowMs;
    targetX = record.predX;
    targetY = record.predY;
  } else {
    // 观测回退路径（原逻辑）：serverPos + 截断速度外推
    const sinceServer = nowMs - record.lastAt;
    if (sinceServer <= VELOCITY_STALE_MS) {
      const leadSec = Math.min(sinceServer, EXTRAPOLATE_MS) / 1000;
      targetX += record.vx * leadSec;
      targetY += record.vy * leadSec;
    } else {
      record.vx = 0;
      record.vy = 0;
    }
  }
  record.displayX += (targetX - record.displayX) * frameK;
  record.displayY += (targetY - record.displayY) * frameK;
}

/** 单实体预测推进：复刻服务端运动学（desired 公式、ramp、步长钳制、到达半径） */
function advancePrediction(record: InterpRecord, nowMs: number): void {
  const kinematics = record.kinematics;
  const targetX = record.predTargetX;
  const targetY = record.predTargetY;
  if (kinematics === null || targetX === null || targetY === null) return;

  const dtSec = Math.min(Math.max((nowMs - record.lastPredAt) / 1000, 0), MAX_PREDICT_SEC);
  record.lastPredAt = nowMs;
  if (dtSec <= 0) return;
  // 本帧覆盖的 tick 数：运动学参数以 tick 为单位，帧率无关地折算
  const ticks = dtSec / TICK_SEC;

  const dx = targetX - record.predX;
  const dy = targetY - record.predY;
  const dist = Math.hypot(dx, dy);
  if (dist <= PREDICTION_ARRIVAL_RADIUS) {
    // 到达（与服端 WAYPOINT_RADIUS 对齐）：清目标，速度按减速曲线停住；pred 停在
    // 原地，随后每 100ms 的校准会把它拉到服务端吸附的格心。
    record.predTargetX = null;
    record.predTargetY = null;
    const decel = kinematics.decelerationSpeed;
    record.predSpeed = decel > 0 ? Math.max(0, record.predSpeed - decel * ticks) : 0;
    return;
  }

  // desired 复刻服务端公式（decel ≤ 0 = 无制动，desired = maxSpeed）
  const decel = kinematics.decelerationSpeed;
  const desired =
    decel > 0
      ? Math.min(kinematics.maxSpeed, Math.sqrt(2 * decel * dist))
      : kinematics.maxSpeed;
  if (record.predSpeed < desired) {
    record.predSpeed = Math.min(desired, record.predSpeed + kinematics.accelerationSpeed * ticks);
  } else {
    // decel ≤ 0 时无衰减项：速度保持（钳在 desired 之上不再增长）
    record.predSpeed = Math.max(desired, record.predSpeed - Math.max(decel, 0) * ticks);
  }
  if (record.predSpeed <= PRED_SPEED_EPSILON) {
    record.predSpeed = 0;
    return;
  }

  // 步长与服务端一致：min(速度×tick 数, 剩余距离)，最后一步恰好落在目标中心
  const step = Math.min(record.predSpeed * ticks, dist);
  record.predX += (dx / dist) * step;
  record.predY += (dy / dist) * step;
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
