/**
 * 传送门流量条的显示值（与 interp.ts 同一套思路：无模拟，只把服务端样本连成连续动画）。
 *
 * 服务端每 tick 比对门的流量，变了就推一帧 portal-update（满额或 0 也原样下发）。若把样本
 * 直接画出来，条会每 100ms 跳一格（1/20 上限），看起来像按固定节奏刷新；这里把每个样本
 * 当一帧关键帧，显示值从上一关键帧匀速滑到新关键帧，时长 = 一个服务端 tick（SLIDE_MS），
 * 于是回充/消耗期间条是连续流动的。重复样本（每 20 tick 的整体重发、同一行的另一条通道）
 * 不打断进行中的滑动。
 *
 * 「滑到满」要滑完再消失：终点为满额的样本在滑动期间仍给出 < max 的显示值，滑完由调用方
 * 按 display >= max 不画。
 */

/** 一段滑动时长（毫秒）= 服务端 tick 间隔 */
const SLIDE_MS = 100;

interface FlowRecord {
  /** 服务端权威值（十进制字符串原样保留，缺失 = null） */
  server: string | null;
  /** 当前显示值（数值） */
  display: number;
  /** 滑动段：display 在 [startAt, startAt + SLIDE_MS] 内从 from 走到 to */
  from: number;
  to: number;
  startAt: number;
}

const records = new Map<number, FlowRecord>();

/** 字符串量 → 数值；非数值（null/""/NaN）= NaN */
function numberOf(value: string | null | undefined): number {
  if (value === null || value === undefined || value === "") return NaN;
  return Number(value);
}

/** 新的权威流量样本：直接落位（snap）或从当前显示值匀速滑过去 */
export function applyFlow(id: number, flow: string | null | undefined, nowMs: number, snap = false): void {
  const server = flow ?? null;
  const value = numberOf(server);
  let record = records.get(id);
  if (record === undefined) {
    if (!Number.isFinite(value)) return;
    records.set(id, { server, display: value, from: value, to: value, startAt: nowMs });
    return;
  }
  record.server = server;
  if (!Number.isFinite(value)) {
    // 样本没带流量：沿用上一个显示值，等后续帧
    return;
  }
  if (record.to === value && !snap) return;
  if (snap) {
    record.from = value;
    record.to = value;
    record.display = value;
    record.startAt = nowMs;
    return;
  }
  record.from = record.display;
  record.to = value;
  record.startAt = nowMs;
}

/** rAF 每帧推进：按时间取显示值 */
function step(record: FlowRecord, nowMs: number): void {
  const t = Math.min(Math.max((nowMs - record.startAt) / SLIDE_MS, 0), 1);
  record.display = record.from + (record.to - record.from) * t;
}

/** 显示流量；无记录/无样本 = null（调用方不画条） */
export function displayFlow(id: number, nowMs: number): number | null {
  const record = records.get(id);
  if (record === undefined || record.server === null) return null;
  step(record, nowMs);
  return record.display;
}

/** 权威流量（未滑动的最新样本）；无 = null */
export function serverFlow(id: number): string | null {
  return records.get(id)?.server ?? null;
}

/** 门拆除：清记录 */
export function dropFlow(id: number): void {
  records.delete(id);
}

/** 维度切换 / 登出时整体重置 */
export function resetFlow(): void {
  records.clear();
}
