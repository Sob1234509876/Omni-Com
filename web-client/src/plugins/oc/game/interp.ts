/**
 * 位置插值 + 运动学预测（Minecraft 风格增量运动包的客户端侧）。
 * 双路径并存，displayOf 语义不变（返回当前显示坐标）：
 * - 预测路径（registry 下发该类型运动学参数 + 当前移动订单目标时启用）：按服务端
 *   OcEngineMovementSystem 的运动学模型逐帧本地积分 pred 位置——desired =
 *   min(maxSpeed, √(2·decel·dist))（decel ≤ 0 无制动，desired = maxSpeed），accel/decel
 *   以 tick 为单位按帧折算，步长 min(速度×tick 数, 剩余距离)，到达半径 0.25（与服端
 *   WAYPOINT_RADIUS 对齐）。显示位置直接取校正后的预测位置（预测输出逐帧连续，无需
 *   再平滑）。校准：每次服务端样本（movement 增量帧 / 250ms 全量校准行）把「预测 vs
 *   服务端」的误差在 200ms 窗口内线性归零（替代跳变系数），>12 瓦硬吸附并清目标。
 *   预测不含地形滑动，采样期漂移由校准窗口收敛。
 * - 回退路径（无运动学）：两次服务端样本之间从当前显示位置**匀速**滑到新样本（时长 =
 *   实际样本间隔，钳 100~300ms）；>12 瓦吸附。无指数趋近、无速度外推——增量包语义
 *   下两次样本间位置近似线性，匀速滑行即是最优估计。
 */

import { PREDICTION_ARRIVAL_RADIUS, TELEPORT_SNAP_TILES } from "./constants";

/** 服务端 tick 周期（秒）：运动学参数以 tick 为单位，帧模拟按 dt/TICK_SEC 折算 tick 数 */
const TICK_SEC = 0.1;
/** 单帧预测推进的时间上限（秒）：后台标签页回来 dt 巨大，钳住避免预测瞬移（校准会接管） */
const MAX_PREDICT_SEC = 0.5;
/** 预测速度的积分下限（瓦/tick），与服端 MOVEMENT_EPSILON 同量级 */
const PRED_SPEED_EPSILON = 1e-4;
/** 预测校准窗口（毫秒）：校准误差在该窗口内线性归零 */
const CALIBRATION_WINDOW_MS = 200;
/** 回退线性插值的时长钳制（毫秒）：实际样本间隔落在窗内按实际值 */
const LERP_MIN_MS = 100;
const LERP_MAX_MS = 300;
/** 预测路径显示跟随系数（60fps 基准）：校准重锚定带来的目标点小跳变（≤1 瓦）由
 * 这层轻量跟随抹平——显示位置每帧向校准目标收敛 30%，约 80ms 滑完，肉眼无感 */
const DISPLAY_BLEND_PER_FRAME = 0.3;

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
  /** 最近一次服务端位置到达时刻（毫秒，performance.now 基准） */
  lastAt: number;
  /** 运动学参数（registry 命中时设置；null = 纯观测回退） */
  kinematics: Kinematics | null;
  /** 预测位置（瓦，服务端运动模型的本地积分结果） */
  predX: number;
  predY: number;
  /** 预测速度（瓦/tick，与服务端 OcEngineMovementSystem 同单位） */
  predSpeed: number;
  /** 预测目标（当前移动订单终点，瓦片中心坐标；null = 无订单/已到达） */
  predTargetX: number | null;
  predTargetY: number | null;
  /** 上一次预测推进时刻（毫秒），帧 dt 与校准都以它为基准 */
  lastPredAt: number;
  /** 校准修正向量（applyServer 时刻的 pred→server 误差），随 200ms 窗口线性归零 */
  corrX: number;
  corrY: number;
  corrStartAt: number;
  /** 回退线性插值段：从 (lerpFrom) 匀速滑到 (lerpTo)，时长 lerpDurationMs */
  lerpFromX: number;
  lerpFromY: number;
  lerpToX: number;
  lerpToY: number;
  lerpStartAt: number;
  lerpDurationMs: number;
  /** 预测路径显示跟随的上帧时刻（毫秒）：blend 系数按帧间隔换算 */
  lastBlendAt: number;
  /** 旋转（圈，服务端样本值；movement 增量 dr 并入，全量行绝对覆盖） */
  serverRot: number;
  /** 当前显示旋转（圈）：沿最短弧匀速滑向 serverRot */
  displayRot: number;
  /** 旋转线性插值段：从 rotFrom 沿最短弧滑到 rotTo，时长 rotDurationMs */
  rotFrom: number;
  rotTo: number;
  rotStartAt: number;
  rotDurationMs: number;
}

/** ±0.5 圈的最短角差（跨 0/1 边界回绕） */
function shortestTurnDelta(from: number, to: number): number {
  let delta = (to - from) % 1;
  if (delta > 0.5) delta -= 1;
  else if (delta < -0.5) delta += 1;
  return delta;
}

function wrap01(value: number): number {
  const v = value % 1;
  return v < 0 ? v + 1 : v;
}

const records = new Map<number, InterpRecord>();

/** 校准剩余系数：1（刚校准）→ 线性降到 0（窗口结束） */
function correctionFactor(record: InterpRecord, nowMs: number): number {
  const t = (nowMs - record.corrStartAt) / CALIBRATION_WINDOW_MS;
  return 1 - Math.min(Math.max(t, 0), 1);
}

/** 实体首次出现：显示/预测位置直接落在服务端位置（不做跨越半张地图的飞入动画） */
export function ensure(id: number, x: number, y: number, nowMs: number): void {
  if (records.has(id)) return;
  records.set(id, {
    serverX: x,
    serverY: y,
    displayX: x,
    displayY: y,
    lastAt: nowMs,
    kinematics: null,
    predX: x,
    predY: y,
    predSpeed: 0,
    predTargetX: null,
    predTargetY: null,
    lastPredAt: nowMs,
    corrX: 0,
    corrY: 0,
    corrStartAt: nowMs,
    lerpFromX: x,
    lerpFromY: y,
    lerpToX: x,
    lerpToY: y,
    lerpStartAt: nowMs,
    lerpDurationMs: 0,
    lastBlendAt: nowMs,
    serverRot: 0,
    displayRot: 0,
    rotFrom: 0,
    rotTo: 0,
    rotStartAt: nowMs,
    rotDurationMs: 0,
  });
}

/** 旋转绝对样本（全量行 rotation）：displayRot 在 100~300ms 内沿最短弧滑到新值 */
export function applyRotation(id: number, rotation: number, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) return;
  record.serverRot = wrap01(rotation);
  record.rotFrom = record.displayRot;
  record.rotTo = record.serverRot;
  record.rotStartAt = nowMs;
  record.rotDurationMs = Math.min(Math.max(nowMs - record.lastAt, 100), 300);
}

/** 旋转增量（movement 帧 dr，已回绕）：并入样本值，随下一帧滑到新朝向 */
export function applyRotationDelta(id: number, dr: number): void {
  const record = records.get(id);
  if (record === undefined) return;
  record.serverRot = wrap01(record.serverRot + dr);
}

/** 旋转读取；记录缺失返回 null（调用方回退 entity.rotation） */
export function rotOf(id: number): number | null {
  const record = records.get(id);
  if (record === undefined) return null;
  return record.displayRot;
}

/** 服务端新位置到达：观测路径设线性插值段；预测路径做线性校准；>12 瓦硬吸附 */
export function applyServer(id: number, x: number, y: number, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) {
    ensure(id, x, y, nowMs);
    return;
  }
  record.serverX = x;
  record.serverY = y;
  record.lastAt = nowMs;

  if (record.kinematics === null) {
    // 回退路径：从当前显示位置匀速滑到新样本（时长 = 实际样本间隔，钳 100~300ms）；
    // >12 瓦 = 传送/卡顿后的跳变，显示位置直接吸附（无滑行动画）。
    const error = Math.hypot(x - record.displayX, y - record.displayY);
    if (error > TELEPORT_SNAP_TILES) {
      record.displayX = x;
      record.displayY = y;
      record.lerpFromX = x;
      record.lerpFromY = y;
      record.lerpToX = x;
      record.lerpToY = y;
      record.lerpStartAt = nowMs;
      record.lerpDurationMs = 1;
    } else {
      record.lerpFromX = record.displayX;
      record.lerpFromY = record.displayY;
      record.lerpToX = x;
      record.lerpToY = y;
      record.lerpStartAt = nowMs;
      record.lerpDurationMs = Math.min(Math.max(nowMs - record.lastAt, LERP_MIN_MS), LERP_MAX_MS);
    }
    return;
  }

  // 预测路径校准：修正向量 = 「有效预测位置 → 服务端位置」的当前误差，随 200ms 窗口
  // 线性归零（每次样本重新锚定窗口）；>12 瓦说明预测已不可信（传送/战斗拖拽/目标突
  // 变），硬吸附并清目标，等下一个订单帧重设。
  const factor = correctionFactor(record, nowMs);
  const effX = record.predX + record.corrX * factor;
  const effY = record.predY + record.corrY * factor;
  const error = Math.hypot(x - effX, y - effY);
  if (error > TELEPORT_SNAP_TILES) {
    record.predX = x;
    record.predY = y;
    record.predSpeed = 0;
    record.predTargetX = null;
    record.predTargetY = null;
    record.corrX = 0;
    record.corrY = 0;
    record.corrStartAt = nowMs;
  } else {
    record.corrX = x - effX;
    record.corrY = y - effY;
    record.corrStartAt = nowMs;
  }
  record.lastPredAt = nowMs;
}

/** 设置实体的运动学参数（registry.entityKinematics 的结果；无参数不调用 = 观测回退） */
export function setKinematics(id: number, kinematics: Kinematics): void {
  const record = records.get(id);
  if (record === undefined) return;
  record.kinematics = kinematics;
}

/**
 * 设置/清除预测目标（当前移动订单的终点，瓦片中心坐标；null 入参 = 清除）。清除后
 * pred 减速停住并随校准窗口贴回服务端位置；目标只在有运动学参数时被 tick 消费。
 */
export function setTarget(id: number, x: number | null, y: number | null): void {
  const record = records.get(id);
  if (record === undefined) return;
  record.predTargetX = x;
  record.predTargetY = y;
}

/** rAF 每帧推进单个实体：预测路径积分 + 线性校准，回退路径匀速滑行 */
export function tick(id: number, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) return;

  // #2 旋转线性插值：displayRot 沿最短弧匀速滑向 serverRot（时长 = 旋转采样间隔钳
  // 100~300ms），跨 0/1 边界回绕； movement 增量与全量行都喂 serverRot。
  const rotT =
    record.rotDurationMs <= 0
      ? 1
      : Math.min(Math.max((nowMs - record.rotStartAt) / record.rotDurationMs, 0), 1);
  record.displayRot = wrap01(
    record.rotFrom + shortestTurnDelta(record.rotFrom, record.rotTo) * rotT,
  );

  if (record.kinematics !== null) {
    if (record.predTargetX !== null && record.predTargetY !== null) {
      // 预测路径：本地按服务端运动模型推进 pred
      advancePrediction(record, nowMs);
    } else {
      // 无目标（到达/无订单）：服务端侧静止，pred 贴住服务端位置
      record.predX = record.serverX;
      record.predY = record.serverY;
      record.predSpeed = 0;
      record.lastPredAt = nowMs;
    }
    // 显示位置跟随校准后的预测位置：每帧收敛 30%（帧率无关换算）。服务端样本会重锚定
    // 校准向量（服务端位置是 1 瓦/跳的阶梯，锚定瞬间目标点有 ≤1 瓦跳变），直接赋值会
    // 把阶梯原样抖给玩家，这层跟随把它变成 ~80ms 的隐形滑行。
    const factor = correctionFactor(record, nowMs);
    const effX = record.predX + record.corrX * factor;
    const effY = record.predY + record.corrY * factor;
    const dt = Math.min(Math.max(nowMs - record.lastBlendAt, 1), 200);
    const blend = 1 - Math.pow(1 - DISPLAY_BLEND_PER_FRAME, dt / 16.7);
    record.displayX += (effX - record.displayX) * blend;
    record.displayY += (effY - record.displayY) * blend;
    record.lastBlendAt = nowMs;
    return;
  }

  // 回退路径：两次服务端样本之间匀速滑行
  const t =
    record.lerpDurationMs <= 0
      ? 1
      : Math.min(Math.max((nowMs - record.lerpStartAt) / record.lerpDurationMs, 0), 1);
  record.displayX = record.lerpFromX + (record.lerpToX - record.lerpFromX) * t;
  record.displayY = record.lerpFromY + (record.lerpToY - record.lerpFromY) * t;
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
    // 原地，随后校准窗口会把它拉到服务端吸附的格心。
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
}
