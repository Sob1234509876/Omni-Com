/**
 * 游戏客户端常量：世界坐标以瓦片为单位（1 tile = 1 世界单位），屏幕像素 = 瓦片 ×
 * tileSize（tileSize = zoom × BASE_TILE_PX）。类型集合对齐 oc-plugin-test 的内容注册名。
 */

/** 单区块边长（瓦片），与服务端 OcServerChunkView 一致 */
export const CHUNK_TILES = 64;

/** zoom=1 时每瓦片屏幕像素（缩放范围 0.5~3 → 12~72 px/瓦片） */
export const BASE_TILE_PX = 24;

export const ZOOM_MIN = 0.5;
export const ZOOM_MAX = 3;

/** 相机边缘滚动：触发边距（屏幕 px）与平移速度（瓦片/秒，zoom=1 基准） */
export const EDGE_MARGIN_PX = 24;
export const PAN_SPEED_TILES_PER_SEC = 14;

/** 键盘平移（方向键/WASD）按住 Ctrl 时的加速倍率：赶路用快速档，贴边滚动不吃加成 */
export const PAN_BOOST_FACTOR = 2;

/** 实体半径缺省兜底（服务端 radius 字段缺席时） */
export const DEFAULT_ENTITY_RADIUS = 0.3;

/** 敌对类型集合 → 红色系渲染（值 = 服务端注册名，即类型的 nameKey） */
export const HOSTILE_TYPES: ReadonlySet<string> = new Set([
  "oc.testplugin.entity.zombie",
  "oc.testplugin.entity.demon",
  "oc.testplugin.entity.hellhound",
]);

/** 可攻击单位（右侧面板分组优先级最高） */
export const COMBAT_TYPES: ReadonlySet<string> = new Set([
  "oc.testplugin.entity.soldier",
  "oc.testplugin.entity.tank",
]);

/** 工程师类单位（次优先级） */
export const ENGINEER_TYPES: ReadonlySet<string> = new Set([
  "oc.engine.entity.player",
  "oc.testplugin.entity.builder-unit",
]);

/** 循环两帧动画的类型（客户端帧动画表现：轻微上下浮动） */
export const ANIMATED_TYPES: ReadonlySet<string> = new Set([
  "oc.testplugin.entity.zombie",
  "oc.testplugin.entity.demon",
  "oc.testplugin.entity.hellhound",
]);

/** 敌对系渲染主色（--oc 主题外的游戏内容色，同 tiles 兜底色表逻辑） */
export const HOSTILE_COLOR = "#d04040";

/**
 * 与玩家的关系（#12）：小地图点、世界单位/建筑默认染色、选中圈、射程圈共用。
 * 我方 = 自己的单位与建筑（含 team=neutral 的玩家化身/基地）；友方 = 同阵营的其他玩家；
 * 中立方 = 无主中立或未知阵营；敌对方 = 敌对阵营。
 */
export type Side = "self" | "friendly" | "neutral" | "enemy";

/** 关系色（#12）：我方绿、友方黄、中立方灰、敌对方红 */
export const SIDE_COLORS: Readonly<Record<Side, string>> = {
  self: "#5adf5a",
  friendly: "#e8c840",
  neutral: "#9aa0aa",
  enemy: HOSTILE_COLOR,
};

/** 玩家阵营的注册名：同阵营的其他玩家视为友方 */
export const PLAYER_TEAM = "oc.testplugin.team.player";
/** 无阵营类型的建筑在服务端行上的 team 值 */
const NEUTRAL_TEAM = "neutral";

/**
 * 敌对阵营注册名（对一切非己方敌对；当前内容只有 undead）。team 是服务端下发的阵营来源，
 * 但服务端目前不下发阵营间关系/颜色，所以客户端先按现有内容建表；未知阵营按中立处理。
 */
export const HOSTILE_TEAM_NAMES: ReadonlySet<string> = new Set([
  "oc.testplugin.team.undead",
]);

/** 带阵营/签署玩家信息的对象（GameEntity / GameBuilding 的交集） */
interface TeamBearer {
  team: string | null;
  ownerId: number | null;
}

/**
 * 对象 → 与玩家的关系（#12），判定顺序：
 * 1. ownerId = 本玩家 → self（覆盖 team=neutral 的玩家化身与基地建筑）；
 * 2. team 在敌对阵营表 → enemy；
 * 3. team = 玩家阵营 → friendly（同阵营其他玩家的单位）；
 * 4. 无阵营（null/neutral）且已有主（其他玩家的基地/化身）→ friendly（同阵营玩家）；
 * 5. 其余（无主中立 / 未知阵营）→ neutral。
 * 当前内容没有独立的友方阵营，黄色只会出现在其他玩家同阵营的单位/建筑上。
 */
export function sideOf(subject: TeamBearer, selfPlayerId: number | null): Side {
  if (selfPlayerId !== null && subject.ownerId === selfPlayerId) return "self";
  if (subject.team !== null && HOSTILE_TEAM_NAMES.has(subject.team)) return "enemy";
  if (subject.team === PLAYER_TEAM) return "friendly";
  if (subject.team === null || subject.team === NEUTRAL_TEAM) {
    return subject.ownerId !== null ? "friendly" : "neutral";
  }
  return "neutral";
}

/** 对象 → 关系色（我方绿 / 友方黄 / 中立方灰 / 敌对方红） */
export function sideColorOf(subject: TeamBearer, selfPlayerId: number | null): string {
  return SIDE_COLORS[sideOf(subject, selfPlayerId)];
}

/**
 * 非我方对象的叠染色；我方返回 null（保持原贴图不染）。世界默认渲染（单位/建筑/炮塔）用它；
 * 小地图直接用 sideColorOf（我方也是绿色点）。
 */
export function sideTintOf(subject: TeamBearer, selfPlayerId: number | null): string | null {
  const side = sideOf(subject, selfPlayerId);
  return side === "self" ? null : SIDE_COLORS[side];
}

/** entity-changed ID 通道单次批量拉取的 id 上限（= 服务端 entity-changed 帧的 id 上限
 * 与 GET /public/oc/entity?ids= 的上限）：一个帧的 ids 恰好装进一个请求，积压更多时分批 */
export const ENTITY_CHANGED_BATCH_CAP = 256;

/**
 * 传送门流量（能量）条：黄色，与血条（红）、盾条（蓝）、建造光束（绿）区分开。
 * 每个传送门组件一根，有 N 个画 N 根（纵向堆叠）；流量满时不画，空的也画（0%）。
 */
/** 进攻线段（选中攻击单位 → 目标） */
export const ATTACK_LINE_COLOR = "rgba(224, 64, 64, 0.7)";
export const ATTACK_LINE_WIDTH_PX = 1.5;
export const PORTAL_FLOW_COLOR = "#e8c840";

/**
 * 载具载员容量条：青色，与血条（红）、盾条（蓝）、传送门流量条（黄）区分开。
 * 每个 carrier 组件一根（纵向堆叠）；空舱/满舱都画，显示装满与否。
 */
export const CAPACITY_BAR_COLOR = "#2dd4bf";

/** 已放置传送门的占地边长（瓦片；锚点 = 2×2 占地的左上角，= 服务端 PORTAL_FOOTPRINT） */
export const PORTAL_FOOTPRINT = 2;

/** 建筑/面板缩写名字的最大字符数 */
export const LABEL_MAX_CHARS = 6;

/** 框选拖动的最小位移（屏幕 px），低于此视为点击 */
export const DRAG_THRESHOLD_PX = 4;

/** 鼠标滚轮缩放的每格因子指数 */
export const WHEEL_ZOOM_FACTOR = 0.0015;

/** F3 调试浮层的 ping 采样周期（毫秒） */
export const PING_INTERVAL_MS = 5000;

/** 未生成区块（404）负缓存重试间隔（毫秒）；WS chunk 就绪帧会提前清掉 */
export const CHUNK_MISS_RETRY_MS = 5000;

/** 同时在途的区块请求数上限 */
export const CHUNK_FETCH_CONCURRENCY = 6;

/** 视野外多少个区块距离内的缓存保留（LRU 释放阈值） */
export const CHUNK_KEEP_RANGE = 8;

/** 雷达覆盖半径（瓦片，以相机为中心 ±N）：固定世界尺度，视野白框大小随缩放联动 */
export const RADAR_RADIUS_TILES = 320;

/** 旅行地图（J 大地图）滚轮缩放的半径下限/上限（瓦片），初始半径 = RADAR_RADIUS_TILES */
export const MAP_RADIUS_MIN_TILES = 64;
export const MAP_RADIUS_MAX_TILES = 2560;

/** 旅行地图滚轮每格的半径乘子（deltaY<0 = 缩小半径 = 放大地图） */
export const MAP_WHEEL_FACTOR = 1.15;

/** 路标数量上限（纯客户端沿用旧服务端契约的 64 条） */
export const WAYPOINT_LIMIT = 64;

/** 路标名称最大字符数（输入框 maxlength 与客户端校验同值） */
export const WAYPOINT_NAME_MAX_CHARS = 32;

/** 路标预设色板（创建对话框色块；#RRGGBB） */
export const WAYPOINT_PRESET_COLORS: readonly string[] = [
  "#e05050",
  "#e08840",
  "#d8c840",
  "#58c858",
  "#40c8c8",
  "#5078e0",
  "#a060e0",
  "#e060a8",
  "#e8e8e8",
  "#8a5a3a",
];

/** entity-changed ID 通道的并发拉取上限：尖峰（区块恢复批量详情变更）超出部分跳过 */

/** 面板收缩状态的 localStorage 键前缀（键 oc.panel-shrink.<typeName>） */
export const PANEL_SHRINK_PREFIX = "oc.panel-shrink.";

/**
 * 有专属炮塔材质的类型（注册名）：坦克的 tank-turret、炮台的 turret-post-turret。其余带炮塔的
 * 类型（玩家随身炮、地狱火、僵尸利爪）没有专门的炮塔材质，客户端不画炮塔——武器照常工作，
 * 只是看不见。
 */
export const TURRET_VISIBLE_TYPES: ReadonlySet<string> = new Set([
  "oc.testplugin.entity.tank",
  "oc.testplugin.building.turret-post",
]);

/** 该类型是否画炮塔 */
export function turretVisible(typeName: string): boolean {
  return TURRET_VISIBLE_TYPES.has(typeName);
}

/** 炮塔射程圈：选中的带炮塔单位脚下的一圈空心圆（线框，不填充）的线宽（屏幕 px） */
export const TURRET_RANGE_LINE_WIDTH_PX = 1;
/** 射程圈线的不透明度（阵营色 × 该值；低对比细线，不抢单位本体） */
export const TURRET_RANGE_LINE_ALPHA = 0.3;
