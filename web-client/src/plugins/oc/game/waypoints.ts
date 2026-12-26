import { ref } from "vue";
import { readJwt } from "../../../shared/auth/jwt";
import { WAYPOINT_LIMIT, WAYPOINT_NAME_MAX_CHARS } from "./constants";

/**
 * 路标表（纯客户端，无服务端接口）：玩家私有的世界坐标标记，持久化在 localStorage，
 * 按 OSA 账号分隔（JWT payload 的 sub 作键后缀，不同账号互不可见；拿不到 sub = 未登录
 * 退回公共键）。模块不主动读盘：进入世界页 / 打开旅行地图 / B 键创建前调
 * ensureWaypointsLoaded()（登录态或账号变化时重读该账号的键），增删后整份数组覆盖写回
 * （set 语义）。解析失败 / 行形状不对的存量数据直接丢弃，从空表开始，不抛错。
 *
 * id 由客户端生成：取现有最大 id + 1（单调递增，不用时间戳）。
 */

/** 路标（客户端持久化对象；字段形状与旧服务端契约一致，便于将来回流） */
export interface OcWaypoint {
  id: number;
  name: string;
  dimensionId: number;
  x: number;
  y: number;
  /** "#RRGGBB" */
  color: string;
}

/** localStorage 公共键（未登录兜底）；登录后 = `oc.waypoints.v1.<jwt sub>` */
const STORAGE_PREFIX = "oc.waypoints.v1";

/** 颜色合法形状（与旧服务端契约一致：#RRGGBB） */
const COLOR_PATTERN = /^#[0-9a-fA-F]{6}$/;

/** 全部路标（响应式；TravelMap 列表与雷达/大地图绘制共用） */
export const waypoints = ref<OcWaypoint[]>([]);

/** 当前已加载的存储键（null = 尚未读过；账号变化后由 ensureWaypointsLoaded 重读） */
let loadedKey: string | null = null;

/** JWT payload 的 sub（OSA 登录用户标识）；解不出 = null */
function jwtSub(): string | null {
  const jwt = readJwt();
  if (jwt === "") return null;
  const parts = jwt.split(".");
  const payload = parts[1];
  if (parts.length !== 3 || payload === undefined) return null;
  const normalized = payload.replaceAll("-", "+").replaceAll("_", "/");
  const padded = normalized + "=".repeat((4 - (normalized.length % 4)) % 4);
  try {
    const claims: unknown = JSON.parse(window.atob(padded));
    const sub = (claims as { sub?: unknown }).sub;
    if (typeof sub === "string" && sub !== "") return sub;
    if (typeof sub === "number") return String(sub);
    return null;
  } catch {
    return null;
  }
}

/** 当前账号的存储键：登录 = 前缀 + "." + sub；未登录 = 公共键 */
function storageKey(): string {
  const sub = jwtSub();
  return sub === null ? STORAGE_PREFIX : `${STORAGE_PREFIX}.${sub}`;
}

/** 存量行形状校验：字段类型全对且颜色合法才收（损坏数据整行丢弃） */
function isWaypointLike(value: unknown): value is OcWaypoint {
  if (typeof value !== "object" || value === null) return false;
  const row = value as Record<string, unknown>;
  return (
    typeof row.id === "number" &&
    Number.isFinite(row.id) &&
    typeof row.name === "string" &&
    typeof row.dimensionId === "number" &&
    Number.isFinite(row.dimensionId) &&
    typeof row.x === "number" &&
    Number.isFinite(row.x) &&
    typeof row.y === "number" &&
    Number.isFinite(row.y) &&
    typeof row.color === "string" &&
    COLOR_PATTERN.test(row.color)
  );
}

/** 读一个键：缺键 / JSON 损坏 / 形状不对 → 空数组（不抛错） */
function readStore(key: string): OcWaypoint[] {
  try {
    const raw = localStorage.getItem(key);
    if (raw === null) return [];
    const parsed: unknown = JSON.parse(raw);
    if (!Array.isArray(parsed)) return [];
    return parsed.filter(isWaypointLike);
  } catch {
    return [];
  }
}

/** 整份数组覆盖写回（set 语义）；写失败（配额满等）静默 */
function persist(): void {
  const key = loadedKey ?? storageKey();
  try {
    localStorage.setItem(key, JSON.stringify(waypoints.value));
  } catch {
    /* 忽略：极小概率配额/隐私模式限制 */
  }
}

/**
 * 确保内存表 = 当前账号盘上的数据：首次访问 / 登录态或账号变化（键变了）时重读；
 * 已是同一键则什么都不做。进世界页、打开旅行地图、B 键创建前调用。
 */
export function ensureWaypointsLoaded(): void {
  const key = storageKey();
  if (key === loadedKey) return;
  loadedKey = key;
  waypoints.value = readStore(key);
}

/** 下一个 id = 现有最大 id + 1（空表 = 1）；单调递增，不用时间戳 */
function nextId(): number {
  let max = 0;
  for (const waypoint of waypoints.value) {
    if (waypoint.id > max) max = waypoint.id;
  }
  return max + 1;
}

/**
 * 新增路标（写内存 + 立即写回）。名称 1~32 字符、颜色 #RRGGBB、总数上限 64：
 * 校验失败返回 null（调用方给提示），成功返回创建后的完整对象。
 */
export function addWaypoint(input: {
  name: string;
  dimensionId: number;
  x: number;
  y: number;
  color: string;
}): OcWaypoint | null {
  const name = input.name.trim();
  if (name.length === 0 || name.length > WAYPOINT_NAME_MAX_CHARS) return null;
  if (!COLOR_PATTERN.test(input.color)) return null;
  if (waypoints.value.length >= WAYPOINT_LIMIT) return null;
  const waypoint: OcWaypoint = {
    id: nextId(),
    name,
    dimensionId: input.dimensionId,
    x: input.x,
    y: input.y,
    color: input.color,
  };
  waypoints.value = [...waypoints.value, waypoint];
  persist();
  return waypoint;
}

/** 删除路标（写内存 + 立即写回）；id 不存在时无变化 */
export function removeWaypoint(id: number): void {
  const before = waypoints.value.length;
  waypoints.value = waypoints.value.filter((waypoint) => waypoint.id !== id);
  if (waypoints.value.length !== before) persist();
}

/** 某维度当前维度的路标（雷达/大地图绘制用；非响应式读取） */
export function waypointsInDimension(dimensionId: number): OcWaypoint[] {
  return waypoints.value.filter((waypoint) => waypoint.dimensionId === dimensionId);
}

/** 登出清理：只清内存态（盘上各账号的数据保留，重新登录后按账号重读） */
export function resetWaypoints(): void {
  waypoints.value = [];
  loadedKey = null;
}
