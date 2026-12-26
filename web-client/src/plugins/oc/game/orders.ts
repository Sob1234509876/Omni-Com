import { getOrders } from "../api/oc";
import { setComponentOrderSnapshot, setOrderSnapshot } from "./state";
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

/**
 * 组件队列（工厂 / 建造臂）的周期校验：结果进 componentOrderSnapshots——建造光束与面板的
 * 组件订单数据源。此前这张表只由 WS 帧喂，没有 REST 来源：订单很短（建造臂速度 5，一栋
 * 建筑 1~2 tick 完工）时结束帧一旦丢掉，快照就永远停在 running，光束不消失。
 * snapshotKey 是快照在表里的键，必须与该队列的帧 hostId 一致（实体宿主的建造臂 = 宿主
 * 实体 id，工厂 = 工厂组件 id），否则校验与帧会写成两条互相看不见的记录。在途按
 * 「宿主:组件」去重；失败静默（宿主或组件刚消失），下一轮再试。
 */
const componentInFlight = new Set<string>();

export function refreshComponent(hostId: number, componentId: number, snapshotKey: number): void {
  const key = `${hostId}:${componentId}`;
  if (componentInFlight.has(key)) return;
  componentInFlight.add(key);
  getOrders(hostId, componentId)
    .then((snapshot) => {
      // key 取调用方给的快照键（建造臂 = 宿主实体 id，工厂 = 组件 id），与帧的落点一致
      setComponentOrderSnapshot(snapshotKey, snapshot);
    })
    .catch(() => {
      // 静默：组件随宿主消失时下一轮自然不再校验
    })
    .finally(() => {
      componentInFlight.delete(key);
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
