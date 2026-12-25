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

/**
 * 相邻两次服务端位置超过这个瓦片数 = 传送（过门、重新落地），不是行走：显示位置直接
 * 跳到新位置并清掉速度估算。最快的单位每 100ms 一 tick 也只走 4/3 格，行走永远够不到。
 */
export const TELEPORT_SNAP_TILES = 12;

/**
 * 移动预测的到达半径（瓦），与服务端 OcEngineMovementSystem 的 WAYPOINT_RADIUS = 0.25
 * 对齐：预测位置进入该半径即视为到达（清目标、按减速曲线停住），与服务端的航点消费
 * 时机一致，避免预测与服务端在到达判定上错位。
 */
export const PREDICTION_ARRIVAL_RADIUS = 0.25;

/**
 * 增量流新鲜窗口（毫秒）：实体在该窗口内收到过 movement 增量时，250ms 全量校验行的
 * 位置视为「生成时刻早于增量的旧值」不被采纳——防止校验行把增量已推进的位置拽回去，
 * 造成 ±1 瓦的锯齿抖动。窗口过期 = 增量流断了，校验行重新成为位置权威。
 */
export const VERIFICATION_TRUST_MS = 500;

/** 校验行位置偏差容忍（瓦）：新鲜窗口内偏差超过它 = 真失步（丢帧/服务端重置），
 * 采纳校验行位置做硬校准；容忍内的微小偏差忽略。 */
export const VERIFICATION_MAX_DRIFT = 3;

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
 * 选中圈按阵营着色（#10）：键 = 实体行 team 注册名，值 = 圈色。undead 系沿用敌对红；
 * 玩家阵营沿用旧 ally 模板的绿（服务端 team 类型不携带颜色值，客户端建表映射并注明）。
 * 未知阵营回退主题 accent。
 */
export const TEAM_RING_COLORS: Readonly<Record<string, string>> = {
  "oc.testplugin.team.undead": HOSTILE_COLOR,
  "oc.testplugin.team.player": "#5adf5a",
};

/** 玩家阵营的注册名（阵营→颜色表 TEAM_RING_COLORS 的键之一） */
export const PLAYER_TEAM = "oc.testplugin.team.player";
/** 无阵营类型的建筑在服务端行上的 team 值 */
const NEUTRAL_TEAM = "neutral";

/** 带阵营/签署玩家信息的对象（GameEntity / GameBuilding 的交集） */
interface TeamBearer {
  team: string | null;
  ownerId: number | null;
}

/**
 * 对象 → 选中圈色（#10）：实体行的 team 直接查表；行上没有 team（旧服务端）或建筑行的
 * team 是无专属颜色的 neutral（服务端建筑类型不带阵营）时，退一步按「签署玩家 = 本玩家」
 * 认作玩家阵营。未知阵营/无法推导 → null（调用方回退 accent）。
 */
export function teamColorOf(subject: TeamBearer, selfPlayerId: number | null): string | null {
  const byTeam = subject.team === null ? undefined : TEAM_RING_COLORS[subject.team];
  if (byTeam !== undefined) return byTeam;
  const uncoloured = subject.team === null || subject.team === NEUTRAL_TEAM;
  if (uncoloured && selfPlayerId !== null && subject.ownerId === selfPlayerId) {
    return TEAM_RING_COLORS[PLAYER_TEAM] ?? null;
  }
  return null;
}

/** entity-changed ID 通道的并发拉取上限：尖峰（区块恢复批量详情变更）超出部分跳过 */
export const ENTITY_FETCH_CONCURRENCY = 8;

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

/** entity-changed ID 通道的并发拉取上限：尖峰（区块恢复批量详情变更）超出部分跳过 */

/** 面板收缩状态的 localStorage 键前缀（键 oc.panel-shrink.<typeName>） */
export const PANEL_SHRINK_PREFIX = "oc.panel-shrink.";
