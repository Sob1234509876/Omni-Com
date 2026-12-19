import { getOrders } from "../api/oc";
import { setOrderSnapshot } from "./state";
import type { OcOrderSnapshot } from "../api/types";

/**
 * 订单快照校验通道：选中实体的 GET /private/oc/orders 由两条路径共同喂——WS
 * order-update 帧（低延迟，state.applyOrderUpdate 热更新镜像）与这里的固定周期校验
 * （每 250ms 轮询对选中实体无条件重拉，无新鲜度/TTL 判断；同一实体在途去重）。周期
 * 校验兜住 WS 断连窗口丢帧：帧丢了下一轮 250ms 校验自动补齐。orderSnapshots 是帧 +
 * 校验共同喂的镜像，不是缓存——没有过期语义，只有「最近一次确认的状态」。
 */

const inFlight = new Set<number>();

/** 单实体校验拉取（在途去重；失败静默，实体可能刚被删除，下一轮再试） */
export function refresh(entityId: number): void {
  if (inFlight.has(entityId)) return;
  inFlight.add(entityId);
  getOrders(entityId)
    .then((snapshot) => {
      setOrderSnapshot(entityId, snapshot);
    })
    .catch(() => {
      // 静默：删除由 entity-changed 的 removed 列表负责，这里只等下一轮
    })
    .finally(() => {
      inFlight.delete(entityId);
    });
}

/** 每轮轮询调用：对选中实体做固定周期校验 */
export function refreshFor(entityIds: number[]): void {
  for (const id of entityIds) {
    refresh(id);
  }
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
  inFlight.clear();
}
