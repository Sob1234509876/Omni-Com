import { ref } from "vue";
import { getPing } from "../api/oc";
import { resolveHttpPath } from "../api/client";
import { endpoints } from "../api/endpoints";
import { useOcSessionStore } from "../stores/session";
import { PING_INTERVAL_MS } from "./constants";

/**
 * F3 调试浮层数据源：
 * - Server 行：默认打码（***），悬浮显示真实地址 = oc.base-url 设置值（空 = 同源
 *   /oc-api 代理说明），取值经 resolveHttpPath 的 baseUrl 逻辑换算；
 * - Ping：每 5s GET /public/oc/ping 取 RTT（粗时钟对齐：offset = serverTime - 本地时刻）；
 * - Engine/Map：bootstrap 的 engineName/mapName；Dimension/Position 由面板直接读 state。
 */

/** 最近一次 RTT（毫秒），-1 = 尚未测到 / 失败 */
export const pingMs = ref(-1);

/** 粗时钟偏移（服务端 - 本地，毫秒），对齐参考用 */
export const clockOffsetMs = ref(0);

/**
 * 最近一次采样到的服务端 TPS（最近一秒实测完成的 tick 数），-1 = 尚未测到 / 旧服务端不带。
 * 随 ping 采样更新（5s 一次）：它是采样时刻的瞬时值，两次采样之间的短暂卡顿看不到
 */
export const serverTps = ref(-1);

/** 鼠标悬停的画布屏幕坐标（画布内标志）——输入模块写入 */
export const mouseScreen = ref({ x: 0, y: 0, inside: false });

/** 鼠标悬停的世界坐标（瓦片）——DebugOverlay 按相机换算 */
export const mouseWorld = ref({ x: 0, y: 0 });

/** debug/normal 模式：debug 模式弹诊断类 toast（任务发送/受理/丢弃流转），normal 保持安静 */
const DEBUG_MODE_KEY = "oc.debug";
export const debugMode = ref(localStorage.getItem(DEBUG_MODE_KEY) === "1");

/** 切换 debug 模式并持久化（F3 调试浮层的开关行） */
export function setDebugMode(on: boolean): void {
  debugMode.value = on;
  localStorage.setItem(DEBUG_MODE_KEY, on ? "1" : "0");
}

let timer: number | null = null;

async function samplePing(): Promise<void> {
  const started = performance.now();
  try {
    const { serverTime, tps } = await getPing();
    pingMs.value = Math.round(performance.now() - started);
    serverTps.value = typeof tps === "number" ? tps : -1;
    clockOffsetMs.value = serverTime - (started + (performance.now() - started)) / 2;
  } catch {
    pingMs.value = -1;
    serverTps.value = -1;
  }
}

/** 页面激活期间启动 5s 周期采样（重复调用安全） */
export function startPingLoop(): void {
  if (timer !== null) return;
  void samplePing();
  timer = window.setInterval(() => void samplePing(), PING_INTERVAL_MS);
}

export function stopPingLoop(): void {
  if (timer === null) return;
  window.clearInterval(timer);
  timer = null;
}

/** Server 行真实地址：配置 baseUrl → 完整 ping 端点 URL；空 → 同源代理说明 */
export function serverAddress(): string {
  const session = useOcSessionStore();
  if (session.baseUrl === "") {
    return "same-origin proxy: /oc-api → :8082";
  }
  return resolveHttpPath(endpoints.ping);
}

/** Server 行打码形态 */
export const SERVER_MASKED = "***";
