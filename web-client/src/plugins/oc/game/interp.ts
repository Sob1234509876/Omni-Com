/**
 * 位置同步的唯一落点（无模拟：不预测、不校准、不插值）。
 *
 * 服务端每 100ms 把位置/朝向变化的实体 id 并进 entity-changed 帧，客户端批量拉回绝对行，
 * 经 state.applyChange → 这里的 applyServer / applyRotation / applyTurret 写入。当前策略是
 * 「直写」：显示值 = 服务端值，tick 不改变任何位置。
 *
 * 记录里把「服务端权威值（serverX/serverY/Facing.server）」与「显示值（displayX/displayY/
 * Facing.display）」分开存：两者此刻恒等，但以后要加插值/预测/回退平滑，只改这个文件——
 * 在 applyXxx 里把权威值落到 server*，在 tick 里让 display* 向它收敛，调用点
 * （displayOf/rotOf/turretOf）不必改动。
 */

/** 单个朝向（圈；车体与炮塔共用）：server = 权威值，display = 当前显示值 */
interface Facing {
  server: number;
  display: number;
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
  /** 车体朝向 */
  body: Facing;
  /** 炮塔朝向（首门炮）；无炮塔 = null */
  turret: Facing | null;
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
    body: { server: 0, display: 0 },
    turret: null,
  });
}

/** 车体绝对朝向（全量行 rotation）：直写显示值 */
export function applyRotation(id: number, rotation: number, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) return;
  record.body.server = wrap01(rotation);
  record.body.display = record.body.server;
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
    record.turret = { server: wrap01(rotation), display: wrap01(rotation) };
    return;
  }
  record.turret.server = wrap01(rotation);
  record.turret.display = record.turret.server;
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

/** 服务端新位置到达：直写——显示位置就是服务端位置 */
export function applyServer(id: number, x: number, y: number, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) {
    ensure(id, x, y, nowMs);
    return;
  }
  record.serverX = x;
  record.serverY = y;
  record.displayX = x;
  record.displayY = y;
  record.lastAt = nowMs;
}

/** rAF 每帧推进单个实体：直写策略下只刷新时间戳，不改变位置 */
export function tick(id: number, nowMs: number): void {
  const record = records.get(id);
  if (record === undefined) return;
  record.lastAt = nowMs;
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
