import { getOrders } from "../api/oc";
import { setOrderSnapshot } from "./state";
import type { OcOrderSnapshot } from "../api/types";
import { ORDERS_TTL_MS } from "./constants";

/**
 * 订单快照缓存：选中实体的 GET /private/oc/orders 结果按 TTL 缓存；WS order-update
 * 帧经 state.applyOrderUpdate 热更新后视为新鲜（重置时间戳）。订单路径渲染
 * （move/attack-move 的 waypoints）从快照提取。
 */

const fetchedAt = new Map<number, number>();
const cache = new Map<number, OcOrderSnapshot>();

/** 读取缓存（过期返回 null；调用方决定是否重拉） */
export function cached(entityId: number, nowMs: number): OcOrderSnapshot | null {
  const at = fetchedAt.get(entityId);
  const snapshot = cache.get(entityId);
  if (at === undefined || snapshot === undefined || nowMs - at > ORDERS_TTL_MS) {
    return null;
  }
  return snapshot;
}

/** 拉取并落缓存（幂等：同一实体在途不重复发） */
const inFlight = new Set<number>();

export function refresh(entityId: number, nowMs: number): void {
  if (inFlight.has(entityId)) return;
  inFlight.add(entityId);
  getOrders(entityId)
    .then((snapshot) => {
      cache.set(entityId, snapshot);
      fetchedAt.set(entityId, nowMs);
      setOrderSnapshot(entityId, snapshot);
    })
    .catch(() => {
      // 实体可能刚被删除/无权限：失败后短冷却，由下次选中重试
      fetchedAt.set(entityId, nowMs - ORDERS_TTL_MS + 500);
    })
    .finally(() => {
      inFlight.delete(entityId);
    });
}

/** 选中集合变化时调用：为缓存过期的选中实体补拉 */
export function refreshFor(entityIds: number[], nowMs: number): void {
  for (const id of entityIds) {
    if (cached(id, nowMs) === null) refresh(id, nowMs);
  }
}

/** WS order-update 到达（state 已热更新）：把快照视为刚拉取过 */
export function markFresh(entityId: number, nowMs: number): void {
  if (cache.has(entityId)) fetchedAt.set(entityId, nowMs);
}

/** move/attack-move 订单的 waypoints（当前 + 排队），供画布虚线路径 */
export function waypointsOf(snapshot: OcOrderSnapshot | null | undefined): Array<{
  x: number;
  y: number;
}> {
  if (snapshot === null || snapshot === undefined) return [];
  const MOVING = new Set(["move", "attack-move"]);
  const out: Array<{ x: number; y: number }> = [];
  for (const order of [snapshot.current, ...snapshot.pending]) {
    if (order === null) continue;
    if (!MOVING.has(order.type)) continue;
    if (order.destinationX === undefined || order.destinationY === undefined) continue;
    out.push({ x: order.destinationX, y: order.destinationY });
  }
  return out;
}

/** 登出 / 维度清理 */
export function reset(): void {
  cache.clear();
  fetchedAt.clear();
  inFlight.clear();
}
