import { readonly, ref } from "vue";
import { resolveWsUrl } from "../api/client";
import { endpoints } from "../api/endpoints";
import type { OcEventFrame } from "../api/types";

/**
 * OC 事件总线客户端：照 osc 的 event-bus 模式——单连接、按 event 字段分发、
 * 断线 3 秒重连。WS 地址固定 /oc-api/private/oc/event-bus?token=<jwt>。
 * OC 特有：入站帧 {"event":"subscribe","dimensionId":n} 收窄兴趣维度（不发=收全部）；
 * 订阅状态本地记忆，重连成功后自动补发（服务端订阅态随会话丢失）。
 * 调试插件另加 onAny 通配监听，供事件日志收录原始帧。
 */
export type WsStatus = "idle" | "connecting" | "open" | "closed";
type FrameHandler = (payload: OcEventFrame) => void;

const RECONNECT_DELAY_MS = 3000;

const status = ref<WsStatus>("idle");
const handlers = new Map<string, Set<FrameHandler>>();
const anyHandlers = new Set<FrameHandler>();
let socket: WebSocket | null = null;
let reconnectTimer: number | null = null;
let urlAccessor: (() => string | null) | null = null;
/** 已请求订阅的维度 id；null = 未订阅（收全部维度） */
let subscribedDimensionId: number | null = null;

export function eventBusStatus(): WsStatus {
  return status.value;
}

export const eventBusStatusRef = readonly(status);

/** 按事件名注册处理器（回调按帧联合收窄到对应变体），返回解绑函数 */
export function onEvent<E extends OcEventFrame["event"]>(
  event: E,
  handler: (payload: Extract<OcEventFrame, { event: E }>) => void,
): () => void {
  const wrapped = handler as FrameHandler;
  let set = handlers.get(event);
  if (set === undefined) {
    set = new Set();
    handlers.set(event, set);
  }
  set.add(wrapped);
  return () => {
    set?.delete(wrapped);
  };
}

/** 通配监听：任何合法入站帧都回调（事件日志用），返回解绑函数 */
export function onAny(handler: FrameHandler): () => void {
  anyHandlers.add(handler);
  return () => {
    anyHandlers.delete(handler);
  };
}

function dispatch(payload: OcEventFrame): void {
  const set = handlers.get(payload.event);
  if (set !== undefined) {
    for (const handler of set) handler(payload);
  }
  for (const handler of anyHandlers) handler(payload);
}

function clearReconnect(): void {
  if (reconnectTimer !== null) {
    window.clearTimeout(reconnectTimer);
    reconnectTimer = null;
  }
}

/** 发送订阅帧；连接未开时先记下，onopen 统一补发 */
export function subscribe(dimensionId: number): void {
  subscribedDimensionId = dimensionId;
  if (socket !== null && socket.readyState === WebSocket.OPEN) {
    socket.send(JSON.stringify({ event: "subscribe", dimensionId }));
  }
}

function sendPendingSubscribe(): void {
  if (socket === null || subscribedDimensionId === null) return;
  socket.send(
    JSON.stringify({ event: "subscribe", dimensionId: subscribedDimensionId }),
  );
}

function open(): void {
  if (urlAccessor === null) return;
  const url = urlAccessor();
  if (url === null) {
    status.value = "idle";
    return;
  }
  clearReconnect();
  status.value = "connecting";
  socket = new WebSocket(url);
  socket.onopen = () => {
    status.value = "open";
    sendPendingSubscribe();
  };
  socket.onmessage = (event: MessageEvent) => {
    try {
      dispatch(JSON.parse(String(event.data)) as OcEventFrame);
    } catch {
      /* 非法帧忽略（服务端只发 JSON 文本帧） */
    }
  };
  socket.onclose = () => {
    socket = null;
    status.value = "closed";
    reconnectTimer = window.setTimeout(open, RECONNECT_DELAY_MS);
  };
  socket.onerror = () => {
    socket?.close();
  };
}

/** 建立连接：accessor 返回 null 表示暂不连（未登录/无 token） */
export function connectEventBus(accessor: () => string | null): void {
  urlAccessor = accessor;
  open();
}

/**
 * 幂等接入：已有连接（含断线重连计时器挂起）时只换 accessor，不重复 open，
 * 供游戏页挂载期反复调用而不产生第二条 socket。
 */
export function ensureEventBus(accessor: () => string | null): void {
  if (status.value === "idle") {
    connectEventBus(accessor);
    return;
  }
  urlAccessor = accessor;
}

export function disconnectEventBus(): void {
  urlAccessor = null;
  clearReconnect();
  subscribedDimensionId = null;
  if (socket !== null) {
    socket.onclose = null;
    socket.close();
    socket = null;
  }
  status.value = "idle";
}

/** 便捷组装 event-bus 的 WS URL（token 必带，供握手验签） */
export function eventBusUrl(jwt: string): string {
  return resolveWsUrl(endpoints.eventBus, { token: jwt });
}
