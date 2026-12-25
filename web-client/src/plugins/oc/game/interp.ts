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
  /** 车体朝向 */
  body: Facing;
  /** 炮塔朝向（首门炮）；无炮塔 = null */
  turret: Facing | null;
  /** 记录刚建立、车体尚未吃到首个样本：首个样本直接落位（不做从 0 起的转身动画） */
  fresh: boolean;
}

/**
 * 一个朝向的双路径插值（车体/炮塔共用；单位 = 圈）：
 * - 预测路径（注册表下发的转速 turnRate + 预测目标 target 时启用）：pred 逐帧按服务端
 *   OcEngineMovementSystem.rotateToward 同式积分（每 tick 最多转 turnRate 圈、最短弧），
 *   服务端样本不直接拽显示值，只重设「pred → 服务端」的校正量并随 200ms 窗口归零；
 * - 回退路径（无转速或无目标）：两次样本之间从当前显示值沿最短弧**匀速**滑到新样本
 *   （时长 = 实际样本间隔，钳 100~300ms）。
 */
interface Facing {
  /** 服务端权威朝向（圈；movement 增量 dr 并入，全量行绝对覆盖） */
  server: number;
  /** 当前显示朝向（圈） */
  display: number;
  /** 匀速插值段：从 lerpFrom 沿最短弧滑到 lerpTo，时长 lerpDurationMs */
  lerpFrom: number;
  lerpTo: number;
  lerpStartAt: number;
  lerpDurationMs: number;
  /** 最近一次样本到达时刻（毫秒）：插值时长 = 实际样本间隔 */
  lastSampleAt: number;
  /** 转速（圈/tick，registry rotationSpeed 原值）；null = 无运动学 → 匀速插值 */
  turnRate: number | null;
  /** 预测朝向（圈）：预测路径的本地积分结果 */
  pred: number;
  /** 预测目标朝向（圈；null = 无目标 → 回退路径） */
  target: number | null;
  /** 上一次预测推进时刻（毫秒） */
  lastPredAt: number;
  /** 校正量（圈，样本到达时 pred→server 的最短弧差），随窗口线性归零 */
  corr: number;
  corrStartAt: number;
}

function newFacing(nowMs: number): Facing {
  return {
    server: 0,
    display: 0,
    lerpFrom: 0,
    lerpTo: 0,
    lerpStartAt: nowMs,
    lerpDurationMs: 0,
    lastSampleAt: nowMs,
    turnRate: null,
    pred: 0,
    target: null,
    lastPredAt: nowMs,
    corr: 0,
    corrStartAt: nowMs,
  };
}

/** ±0.5 圈的最短角差（跨 0/1 边界回绕） */
function shortestTurnDelta(from: number, to: number): number {
  let delta = (to - from) % 1;
  if (delta > 0.5) delta -= 1;
  else if (delta < -0.5) delta += 1;
  return delta;
}

/** 服务端 rotateToward 同式：朝 to 沿最短弧最多转 maxDelta 圈 */
function rotateToward(current: number, to: number, maxDelta: number): number {
  const delta = shortestTurnDelta(current, to);
  return wrap01(current + Math.sign(delta) * Math.min(Math.abs(delta), Math.max(maxDelta, 0)));
}

function predicting(facing: Facing): boolean {
  return facing.turnRate !== null && facing.target !== null;
}

/** 预测路径启用瞬间：pred 从当前显示值起算，旧校正量作废（车体/炮塔首见即连续） */
function armPrediction(facing: Facing, nowMs: number): void {
  facing.pred = facing.display;
  facing.lastPredAt = nowMs;
  facing.corr = 0;
  facing.corrStartAt = nowMs;
}

/** 从当前显示值起一段匀速插值（时长钳 100~300ms；0 = 立即吸附） */
function startLerp(facing: Facing, nowMs: number, durationMs: number): void {
  facing.lerpFrom = facing.display;
  facing.lerpTo = facing.server;
  facing.lerpStartAt = nowMs;
  const duration = durationMs <= 0 ? 1 : Math.min(Math.max(durationMs, LERP_MIN_MS), LERP_MAX_MS);
  facing.lerpDurationMs = duration;
}

/** 绝对样本：预测路径只重设校正量；回退路径起一段匀速插值（时长 = 实际样本间隔） */
function applyFacingSample(facing: Facing, server: number, nowMs: number): void {
  facing.server = wrap01(server);
  const interval = nowMs - facing.lastSampleAt;
  facing.lastSampleAt = nowMs;
  if (predicting(facing)) {
    facing.corr = shortestTurnDelta(facing.pred, facing.server);
    facing.corrStartAt = nowMs;
    return;
  }
  startLerp(facing, nowMs, interval);
}

function tickFacing(facing: Facing, nowMs: number): void {
  if (predicting(facing)) {
    const dtSec = Math.min(Math.max((nowMs - facing.lastPredAt) / 1000, 0), MAX_PREDICT_SEC);
    facing.lastPredAt = nowMs;
    if (dtSec > 0) {
      facing.pred = rotateToward(
        facing.pred,
        facing.target as number,
        (facing.turnRate as number) * (dtSec / TICK_SEC),
      );
    }
    const t = (nowMs - facing.corrStartAt) / CALIBRATION_WINDOW_MS;
    facing.display = wrap01(facing.pred + facing.corr * (1 - Math.min(Math.max(t, 0), 1)));
    return;
  }
  const t =
    facing.lerpDurationMs <= 0
      ? 1
      : Math.min(Math.max((nowMs - facing.lerpStartAt) / facing.lerpDurationMs, 0), 1);
  facing.display = wrap01(
    facing.lerpFrom + shortestTurnDelta(facing.lerpFrom, facing.lerpTo) * t,
  );
}

/** 位移向量（瓦片）→ 朝向角（圈，与服务端 rotationOf 同式） */
function rotationOfTurns(dx: number, dy: number): number {
  return Math.atan2(dy, dx) / (Math.PI * 2);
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
    body: newFacing(nowMs),
    turret: null,
    fresh: true,
  });
}

/** 首见样本直接落位（entity.rotation / turretRotation 是全量行的绝对值） */
function initFacing(facing: Facing, server: number): void {
  const value = wrap01(server);
  facing.server = value;
  facing.display = value;
  facing.pred = value;
}

/** 车体绝对样本（全量行 rotation / 首见）：沿最短弧插值/校正到新值 */
export function applyRotation(id: number, rotation: number, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) return;
  if (record.fresh) {
    record.fresh = false;
    initFacing(record.body, rotation);
    return;
  }
  applyFacingSample(record.body, rotation, nowMs);
}

/** 车体增量（movement 帧 dr，已回绕）：并入样本值 */
export function applyRotationDelta(id: number, dr: number): void {
  const record = records.get(id);
  if (record === undefined) return;
  record.body.server = wrap01(record.body.server + dr);
}

/** 炮塔绝对样本（全量行 turretRotation）：无炮塔（null）时丢弃炮塔记录 */
export function applyTurret(id: number, rotation: number | null | undefined, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) return;
  if (rotation === null || rotation === undefined) {
    record.turret = null;
    return;
  }
  if (record.turret === null) {
    // 炮塔记录继承车体转速（注册表无 turret kind，转速取宿主实体条目）
    const turret = newFacing(nowMs);
    turret.turnRate = record.body.turnRate;
    initFacing(turret, rotation);
    record.turret = turret;
    return;
  }
  applyFacingSample(record.turret, rotation, nowMs);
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

/**
 * 设置转向速率（registry rotationSpeed，圈/tick；null = 无运动学，朝向走匀速插值）。
 * 车体与炮塔同值。
 */
export function setTurnRate(id: number, circlesPerTick: number | null, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) return;
  const wasPredictingBody = predicting(record.body);
  const wasPredictingTurret = record.turret !== null && predicting(record.turret);
  record.body.turnRate = circlesPerTick;
  if (record.turret !== null) record.turret.turnRate = circlesPerTick;
  // 路径切换瞬间从当前显示值续接：→ 预测以显示值为 pred 起点；→ 回退起一段短插值
  rearm(record.body, wasPredictingBody, nowMs);
  if (record.turret !== null) rearm(record.turret, wasPredictingTurret, nowMs);
}

/** 转速变更后的路径续接（目标不变）：预测路径的启用状态与变更前不同才切换 */
function rearm(facing: Facing, wasPredicting: boolean, nowMs: number): void {
  const nowPredicting = predicting(facing);
  if (!wasPredicting && nowPredicting) armPrediction(facing, nowMs);
  else if (wasPredicting && !nowPredicting) startLerp(facing, nowMs, LERP_MIN_MS);
}

/**
 * 炮塔预测目标（世界坐标；null = 无显式目标）。服务端炮塔只在有目标时按转速转向
 * （OcEngineCombatSystem.stepTurret），无目标时停在原地——客户端同款：无目标走匀速
 * 插值贴住服务端样本。
 */
export function setTurretTarget(
  id: number,
  x: number | null,
  y: number | null,
  nowMs: number,
): void {
  const record = records.get(id);
  if (record === undefined || record.turret === null) return;
  armOrFollow(
    record.turret,
    x === null || y === null ? null : rotationOfTurns(x - record.predX, y - record.predY),
    nowMs,
  );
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
  // 位置目标清除（订单结束）时车体预测目标一并清除；新目标的方向由预测推进逐帧给出
  if (x === null && y === null && record.body.target !== null) {
    record.body.target = null;
    startLerp(record.body, record.lastPredAt, LERP_MIN_MS);
  }
}

/** rAF 每帧推进单个实体：预测路径积分 + 线性校准，回退路径匀速滑行 */
export function tick(id: number, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) return;

  // #2 朝向插值：车体 + 炮塔各推进一格（预测路径按转速积分 + 校正，回退路径匀速滑行）
  tickFacing(record.body, nowMs);
  if (record.turret !== null) tickFacing(record.turret, nowMs);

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
    // 到达 = 车体不再转向：预测目标清空，朝向切回匀速插值贴住服务端样本
    if (predicting(record.body)) {
      record.body.target = null;
      startLerp(record.body, nowMs, LERP_MIN_MS);
    }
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
    if (predicting(record.body)) {
      record.body.target = null;
      startLerp(record.body, nowMs, LERP_MIN_MS);
    }
    return;
  }

  // 步长与服务端一致：min(速度×tick 数, 剩余距离)，最后一步恰好落在目标中心
  const step = Math.min(record.predSpeed * ticks, dist);
  record.predX += (dx / dist) * step;
  record.predY += (dy / dist) * step;
  // 车体预测目标 = 行走方向（服务端每 tick rotateToward 朝向航点）；目标随 pred 推进刷新
  armOrFollow(record.body, rotationOfTurns(dx, dy), nowMs);
}

/** 设定朝向的预测目标并处理路径切换（启用 = pred 从显示值起算；停用 = 起一段短插值） */
function armOrFollow(facing: Facing, target: number | null, nowMs: number): void {
  const wasPredicting = predicting(facing);
  facing.target = target;
  if (!wasPredicting && predicting(facing)) armPrediction(facing, nowMs);
  else if (wasPredicting && !predicting(facing)) startLerp(facing, nowMs, LERP_MIN_MS);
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
