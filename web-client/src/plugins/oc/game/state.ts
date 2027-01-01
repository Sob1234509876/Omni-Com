import { ref } from "vue";
import type {
  OcBootstrap,
  OcBuilding,
  OcBulletsFrame,
  OcCarrierDetail,
  OcBuilderDetail,
  OcDimension,
  OcEntity,
  OcEntityChangeLine,
  OcFactoryDetail,
  OcInventoryDetail,
  OcOrderSnapshot,
  OcOrderUpdateFrame,
  OcPortal,
  OcPortalUpdateFrame,
  OcPortalDetail,
} from "../api/types";
import { DEFAULT_ENTITY_RADIUS, PORTAL_FOOTPRINT } from "./constants";
import { readJwtSub } from "../../../shared/auth/jwt";
import * as interp from "./interp";
import * as flow from "./flow";

/**
 * 世界状态中心（非响应式 Map + 少量响应式 ref 的混合）：
 * - 实体/建筑表是高频写入的普通 Map，canvas 每帧直接读，不走响应式（性能）；
 * - 选择集 / 当前维度 / UI 版本号是 ref，供 Vue 面板做 computed；
 * - uiVersion 在 WS 帧到达时按 4Hz 节流自增，驱动面板重算血量/订单等文本。
 */

/** 游戏内实体（服务端推送 + 客户端动画态） */
export interface GameEntity {
  id: number;
  typeName: string;
  dimensionId: number;
  /** 服务端权威位置（瓦片，连续坐标） */
  x: number;
  y: number;
  /** 朝向，单位 = 圈（服务端 rotationOf：atan2/(2π)，1 = 一整圈） */
  rotation: number;
  health: string;
  shield: string;
  radius: number;
  /** 阵营注册名（选中圈按阵营着色；缺席 = 中立默认色） */
  team: string | null;
  /** 第一门炮的朝向（圈，服务端权威）；缺席 = 无炮塔/旧服务端 */
  turretRotation: number | null;
  /** 类型生命/护盾上限（十进制字符串；血条/盾条分母；缺席 = 不画条） */
  maxHealth: string | null;
  maxShield: string | null;
  /** 签署归属的玩家 id（阵营色推导）；无 = null */
  ownerId: number | null;
  /* 实时组件实例详情（实体行统一携带；无该组件 = null）：
   * factory/carriers[].id/builder.id 与 inventories[].id 是 PRODUCE/TRAIN/BUILD/DEBARK/
   * TRANSFER 等命令真正执行的组件槽位 id，面板段落与命令 payload 都按它取 */
  factory: OcFactoryDetail | null;
  /** 载具组件列表（每个 carrier 一根容量条）；无 = null */
  carriers: OcCarrierDetail[] | null;
  inventories: OcInventoryDetail[] | null;
  builder: OcBuilderDetail | null;
  /** 挂载的传送门组件（每个一根能量条；null = 无该组件） */
  portals: OcPortalDetail[] | null;
}

/** 游戏内建筑（占地 width×height 瓦片） */
export interface GameBuilding {
  id: number;
  typeName: string;
  dimensionId: number;
  x: number;
  y: number;
  width: number;
  height: number;
  health: string;
  shield: string;
  /** 施工中标记（半透明渲染、不可操作、不回血） */
  isBuilding: boolean;
  /** 第一门炮的朝向（圈）；turret-post 等建筑渲染炮管用 */
  turretRotation: number | null;
  /** 类型生命/护盾上限（十进制字符串；血条/盾条分母） */
  maxHealth: string | null;
  maxShield: string | null;
  /** 阵营注册名（行上带了就用；旧服务端不带时为 null） */
  team: string | null;
  /** 签署归属的玩家 id（阵营色推导：等于本玩家 → 玩家阵营色）；无 = null */
  ownerId: number | null;
  /* 实时组件实例详情（建筑行统一携带；无该组件 = null）：
   * factory.id 是 PRODUCE/TRAIN 命令的组件槽位 id，inventories[].id 是 TRANSFER
   * 命令的源库存槽位 id，面板建筑条目的工厂/库存段落按它渲染与发命令 */
  factory: OcFactoryDetail | null;
  inventories: OcInventoryDetail[] | null;
  /** 挂载的传送门组件（每个一根能量条；null = 无该组件） */
  portals: OcPortalDetail[] | null;
}

/** 入表行的施工态：新键 isBuilding 优先，旧键 building（布尔 true）兜底；两键都没有 = undefined（未变，保留已有值） */
function isBuildingOf(row: { isBuilding?: boolean; building?: boolean }): boolean | undefined {
  if (row.isBuilding !== undefined) return row.isBuilding;
  return row.building === true ? true : undefined;
}

/** 游戏内传送门（= OcServerApiPortal；锚点瓦片整数坐标，目的地未配对时三槽位 null） */
export type GamePortal = OcPortal;

/** 实时实例详情镜像（Factory/Carrier/Inventory/Builder 组件）：实体行详情的二级来源，
 *  与 GameEntity 上的详情槽位同步写入；面板段落优先读实体字段，此处兜底 */
export interface OcEntityDetails {
  factory?: OcFactoryDetail;
  carriers?: OcCarrierDetail[];
  inventories?: OcInventoryDetail[];
  builder?: OcBuilderDetail;
  building?: { width: number; height: number };
}

/* ---------- 响应式状态 ---------- */

export const bootstrap = ref<OcBootstrap | null>(null);
export const currentDimensionId = ref(0);
export const playerId = ref<number | null>(null);

/** 选择集（实体 id，含建筑与已放置的传送门）；数组保序（第一个 = 框选代表）。
 * id → 本地对象的解析顺序固定：实体表 → 建筑表 → 传送门表 */
export const selectedIds = ref<number[]>([]);

/** UI 版本号：WS 高频帧按 4Hz 节流自增，面板 computed 依赖它重算 */
export const uiVersion = ref(0);

/** 建造放置模式：非 null 时下一次画布左键 = 发 BUILD（recipeName + 落点） */
export const buildPlacing = ref<string | null>(null);

/** 请求相机跳到 spawn（avatar 实体出现时消费一次；进世界/切维度时置 true） */
export const pendingCenter = ref(true);

/** 跨面板拖拽中的转移条目（库存条目拖到画布单位上松开 → TRANSFER） */
export interface PendingTransfer {
  sourceEntityId: number;
  sourceInventoryId: number;
  itemName: string;
  amount: string;
}
export const pendingTransfer = ref<PendingTransfer | null>(null);

/* ---------- 非响应式高频表 ---------- */

export const entities = new Map<number, GameEntity>();
export const buildings = new Map<number, GameBuilding>();
/**
 * 飞行中的子弹（bullets 帧全量替换）：id → 服务端最新样本 + 收到本帧时的显示位置。
 * 只按服务端样本同步、不做任何向前外推：每收到一帧，就从「当前显示位置」线性滑到最新样本
 * （100ms，和实体 interp 同一节奏，见 render.ts drawBullets）；首帧没有上一帧，先在本帧位置
 * 出现。服务端在命中前最后一帧发的是接触点，下一帧子弹和目标一起消失，所以子弹永远画不到
 * 目标身后。
 */
export interface GameBullet {
  id: number;
  typeName: string;
  dimensionId: number;
  /** 服务端最新样本的权威位置（瓦片，连续坐标） */
  x: number;
  y: number;
  /** 服务端最新样本的飞行方向（圈；服务端 rotationOf：0 = +X 东） */
  rotation: number;
  /** 速度（瓦/tick；随协议保留，客户端绘制不再使用） */
  speed: number;
  /** 本帧滑动起点：收到本帧时子弹正在显示的位置（从上一帧样本的滑动进度接续） */
  fromX: number;
  fromY: number;
  /** 本帧滑动起点的朝向（圈）与到最新朝向的最短弧差 */
  fromRotation: number;
  rotationDelta: number;
  /** 开火方阵营注册名（无贴图回退着色用） */
  team: string | null;
  /** 本帧到达时刻（performance.now 基准），也是本段滑动的起点时刻 */
  receivedAt: number;
}

export const bullets = new Map<number, GameBullet>();
export const entityDetails = new Map<number, OcEntityDetails>();
/** 已放置的传送门（组件实例 id → 门；chunk view 与 portal-update 帧共同维护） */
export const portals = new Map<number, GamePortal>();

/**
 * 本玩家的账号 id（关系色判定「我方/友方/敌方」用，见 constants.sideOf）。注意：playerId
 * 是**化身实体 id**，不是账号 id；实体/建筑行上的 ownerId 才是账号 id。优先取本玩家化身
 * 行的 ownerId（与服务端签署一致，input.ts 双击选己方同源）；化身尚未进入本地表时退一步
 * 用 OSA JWT 的 sub（= 服务端按 sub 懒创建玩家用的账号 id）；都拿不到返回 null。
 */
export function selfOwnerId(): number | null {
  const avatarId = playerId.value;
  if (avatarId !== null) {
    const owner = entities.get(avatarId)?.ownerId;
    if (owner !== undefined && owner !== null) return owner;
  }
  const sub = readJwtSub();
  if (sub !== null && /^\d+$/.test(sub)) {
    const parsed = Number(sub);
    if (Number.isSafeInteger(parsed)) return parsed;
  }
  return null;
}

/** 实体自身订单队列的快照（GET /private/oc/orders 缓存 + hostKind=entity 的 order-update 帧热更新）；
 * 键 = 宿主实体 id */
export const orderSnapshots = new Map<number, OcOrderSnapshot>();

/**
 * 组件订单队列的快照（hostKind=factory/builder 的 order-update 帧；REST 快照只覆盖实体自身
 * 队列，组件队列没有 REST 来源）。键 = 帧 hostId：factory = 工厂组件实例 id；实体宿主的
 * builder = 宿主实体 id；建筑宿主的 builder = 建造臂组件 id。与 orderSnapshots 分表存放：
 * 两张表的键会撞（实体建造臂帧的 hostId 就是实体 id），同表会让 250ms 的 REST 校验把建造/
 * 生产订单冲成「空闲」。
 */
export const componentOrderSnapshots = new Map<number, OcOrderSnapshot>();

/** 当前观看的维度名（bootstrap 里查，debug 面板显示） */
export function currentDimension(): OcDimension | null {
  const all = bootstrap.value?.dimensions ?? [];
  return all.find((dimension) => dimension.id === currentDimensionId.value) ?? null;
}

/* ---------- 写入路径（WS 帧 / REST 快照） ---------- */

let lastUiBump = 0;

/**
 * 每实体最近一次入表行的请求发起时刻（毫秒，performance.now 基准）。位置行来自两条通道
 * （250ms 区块轮询 / entity-changed 的批量拉取），响应到达顺序不保证与发起顺序一致：
 * 先发起的旧响应后到会把位置拽回上一 tick。带 issuedAt 入表的行只在它不早于该实体已入表
 * 的最新一行时采纳（纯到达顺序对齐，不做偏差容忍判断）；不带 issuedAt 的入表（WS 快照等）
 * 无条件采纳。
 */
const appliedIssuedAt = new Map<number, number>();

/** WS 高频节流：≥250ms 才 bump 一次 uiVersion */
function bumpUi(nowMs: number): void {
  if (nowMs - lastUiBump < 250) return;
  lastUiBump = nowMs;
  uiVersion.value++;
}

/** entity-update 单行：add/set 落表（radius 缺席 0.3 兜底），remove 出表 */
export function applyChange(line: OcEntityChangeLine, nowMs: number): void {
  if (line.kind === "remove") {
    removeEntityEverywhere(line.id, nowMs);
    return;
  }
  if (line.width !== null && line.width !== undefined) {
    // 建筑行：带 width/height 无 rotation；工厂/库存详情随行写入（订单/库存变化随下一行刷新）
    const previous = buildings.get(line.id);
    buildings.set(line.id, {
      id: line.id,
      typeName: line.typeName,
      dimensionId: line.dimensionId,
      x: line.x,
      y: line.y,
      width: line.width,
      height: line.height ?? 1,
      health: line.health,
      shield: line.shield,
      isBuilding: isBuildingOf(line) ?? previous?.isBuilding ?? false,
      team: line.team ?? previous?.team ?? null,
      ownerId: line.ownerId === undefined ? (previous?.ownerId ?? null) : line.ownerId,
      turretRotation:
        line.turretRotation === undefined
          ? (previous?.turretRotation ?? null)
          : line.turretRotation,
      maxHealth: line.maxHealth ?? previous?.maxHealth ?? null,
      maxShield: line.maxShield ?? previous?.maxShield ?? null,
      factory: line.factory ?? null,
      inventories: line.inventories ?? null,
      // 传送门流量：行上带了就整体替换（set：挂载组件的完整列表），旧服务端缺席保留已有值
      portals: line.portals === undefined ? (previous?.portals ?? null) : line.portals,
    });
    // #3 建筑炮塔进 interp：记录锚在 footprint 中心，turretRotation 绝对值直写；render 每帧 tick
    interp.ensure(
      line.id,
      line.x + (line.width ?? 1) / 2,
      line.y + (line.height ?? 1) / 2,
      nowMs,
    );
    interp.applyTurret(line.id, buildings.get(line.id)?.turretRotation ?? null, nowMs);
    if (previous !== undefined && previous.typeName !== line.typeName) {
      // 理论不发生（建筑类型不变），防御：类型变了把实体表里的旧影清掉；
      // 清实体必须联动清选中，否则 selectedIds 挂死 id（命令入口过滤后静默）
      if (entities.delete(line.id)) removeSelected(line.id);
    }
  } else {
    const previous = entities.get(line.id);
    const rotation = line.rotation ?? previous?.rotation ?? 0;
    // 详情四槽位不随移动行下发（低频状态走 entity-changed ID 通道）：槽位缺席
    // （undefined）= 未变，保留已有值；显式 null = 服务端确认无该组件。REST 快照的
    // 全量行始终带槽位（null 或对象），照常覆盖。
    const factory = line.factory === undefined ? (previous?.factory ?? null) : line.factory;
    const carriers = line.carriers === undefined ? (previous?.carriers ?? null) : line.carriers;
    const inventories =
      line.inventories === undefined ? (previous?.inventories ?? null) : line.inventories;
    const builder = line.builder === undefined ? (previous?.builder ?? null) : line.builder;
    const entity: GameEntity = {
      id: line.id,
      typeName: line.typeName,
      dimensionId: line.dimensionId,
      x: line.x,
      y: line.y,
      rotation,
      health: line.health,
      shield: line.shield,
      radius: line.radius ?? previous?.radius ?? DEFAULT_ENTITY_RADIUS,
      team: line.team ?? previous?.team ?? null,
      turretRotation:
        line.turretRotation === undefined
          ? (previous?.turretRotation ?? null)
          : line.turretRotation,
      maxHealth: line.maxHealth === undefined ? (previous?.maxHealth ?? null) : line.maxHealth,
      maxShield: line.maxShield === undefined ? (previous?.maxShield ?? null) : line.maxShield,
      ownerId: line.ownerId === undefined ? (previous?.ownerId ?? null) : line.ownerId,
      factory,
      carriers,
      inventories,
      builder,
      // 传送门流量：行上带了就整体替换（set：挂载组件的完整列表），缺席保留已有值
      portals: line.portals === undefined ? (previous?.portals ?? null) : line.portals,
    };
    entities.set(line.id, entity);
    mirrorDetails(line.id, entity);
    // 位置同步只经 interp（直写策略，见该文件头注释）：车体/炮塔朝向与位置都是行上的绝对值
    interp.ensure(line.id, line.x, line.y, nowMs);
    interp.applyRotation(line.id, rotation, nowMs);
    interp.applyTurret(line.id, entity.turretRotation, nowMs);
    interp.applyServer(line.id, line.x, line.y, nowMs);
    buildings.delete(line.id);
  }
  bumpUi(nowMs);
}

/** 实体离场清理（applyChange 的 remove 分支与 entity-changed 的 removed 列表共用）：
 * 出实体/建筑表、订单快照、详情镜像、插值记录与选中态联动清除 */
export function removeEntityEverywhere(id: number, nowMs: number): void {
  entities.delete(id);
  buildings.delete(id);
  orderSnapshots.delete(id);
  componentOrderSnapshots.delete(id);
  entityDetails.delete(id);
  appliedIssuedAt.delete(id);
  interp.drop(id);
  removeSelected(id);
  bumpUi(nowMs);
}

/** entity-changed 帧的 removed 列表：与 remove 变更行同款清理 */
export function applyRemovals(ids: number[], nowMs: number): void {
  for (const id of ids) {
    removeEntityEverywhere(id, nowMs);
  }
}

/**
 * bullets 帧入表：全量替换该维度的子弹表。每行写入最新服务端样本，并把滑动起点设成
 * 「收到本帧时的当前显示位置」——旧滑动走到哪就从哪接着滑，帧间隔抖动时也不会跳（与
 * interp.applyServer 同一做法）；本帧没有的旧行 = 服务端已移除（命中结算完/寿命结束），
 * 直接删除。只按服务端样本同步，没有任何向前外推；只动帧所属维度，别的维度残留由维度切换/
 * 登出/重新订阅时的 clearBullets 清掉。
 */
export function applyBullets(frame: OcBulletsFrame, nowMs: number): void {
  const seen = new Set<number>();
  for (const row of frame.bullets) {
    seen.add(row.id);
    const dimensionId = row.dimensionId ?? frame.dimensionId;
    const previous = bullets.get(row.id);
    let fromX = row.x;
    let fromY = row.y;
    let fromRotation = row.rotation;
    if (previous !== undefined && previous.dimensionId === dimensionId) {
      const t = Math.min(Math.max((nowMs - previous.receivedAt) / interp.SLIDE_MS, 0), 1);
      fromX = previous.fromX + (previous.x - previous.fromX) * t;
      fromY = previous.fromY + (previous.y - previous.fromY) * t;
      fromRotation = previous.fromRotation + previous.rotationDelta * t;
    }
    let rotationDelta = row.rotation - fromRotation;
    rotationDelta -= Math.round(rotationDelta);
    bullets.set(row.id, {
      id: row.id,
      typeName: row.typeName,
      dimensionId,
      x: row.x,
      y: row.y,
      rotation: row.rotation,
      speed: Number.isFinite(row.speed) ? row.speed : 0,
      fromX,
      fromY,
      fromRotation,
      rotationDelta,
      team: row.team ?? null,
      receivedAt: nowMs,
    });
  }
  for (const [id, bullet] of bullets) {
    if (bullet.dimensionId === frame.dimensionId && !seen.has(id)) {
      bullets.delete(id);
    }
  }
}

/** 清空子弹表（维度切换 / 登出 / 重新订阅快照时）；传 dimensionId 只清该维度 */
export function clearBullets(dimensionId?: number): void {
  if (dimensionId === undefined) {
    bullets.clear();
    return;
  }
  for (const [id, bullet] of bullets) {
    if (bullet.dimensionId === dimensionId) bullets.delete(id);
  }
}

/** 实体行详情 → entityDetails 镜像（二级来源；四个槽位全空 = 组件已消失，清条目） */
function mirrorDetails(id: number, entity: GameEntity): void {
  if (
    entity.factory === null &&
    (entity.carriers === null || entity.carriers.length === 0) &&
    entity.inventories === null &&
    entity.builder === null
  ) {
    entityDetails.delete(id);
    return;
  }
  entityDetails.set(id, {
    ...(entity.factory !== null ? { factory: entity.factory } : {}),
    ...(entity.carriers !== null && entity.carriers.length > 0
      ? { carriers: entity.carriers }
      : {}),
    ...(entity.inventories !== null ? { inventories: entity.inventories } : {}),
    ...(entity.builder !== null ? { builder: entity.builder } : {}),
  });
}

/**
 * REST 快照入表（entities 拉取/snapshot 帧；组件详情槽位随行带进 applyChange）。
 * issuedAt = 这批行的请求发起时刻：早于该实体已入表最新一行的行跳过（见 appliedIssuedAt）；
 * 省略 = 无顺序约束，无条件入表。
 */
export function ingestEntities(list: OcEntity[], nowMs: number, issuedAt?: number): void {
  for (const item of list) {
    if (issuedAt !== undefined && issuedAt < (appliedIssuedAt.get(item.id) ?? -Infinity)) {
      continue;
    }
    appliedIssuedAt.set(item.id, issuedAt ?? -Infinity);
    const underConstruction = isBuildingOf(item);
    applyChange(
      {
        id: item.id,
        typeName: item.typeName,
        kind: "set",
        dimensionId: item.dimensionId,
        x: item.x,
        y: item.y,
        rotation: item.rotation,
        ...(item.radius !== undefined ? { radius: item.radius } : {}),
        // width 在场 = 按 ID 拉到的建筑行：透传给 applyChange 的建筑分支（落建筑表）
        ...(item.width !== undefined ? { width: item.width, height: item.height ?? 1 } : {}),
        health: item.health,
        shield: item.shield,
        factory: item.factory ?? null,
        carriers: item.carriers ?? null,
        inventories: item.inventories ?? null,
        builder: item.builder ?? null,
        // 行上的可选字段原样透传（undefined = 未变保留已有值）：阵营/炮塔朝向/血盾
        // 上限是选中圈色、炮塔绘制与血条的数据源，施工态标记决定建筑半透明
        ...(item.team !== undefined ? { team: item.team } : {}),
        ...(item.turretRotation !== undefined ? { turretRotation: item.turretRotation } : {}),
        ...(item.maxHealth !== undefined ? { maxHealth: item.maxHealth } : {}),
        ...(item.maxShield !== undefined ? { maxShield: item.maxShield } : {}),
        ...(item.ownerId !== undefined ? { ownerId: item.ownerId } : {}),
        ...(underConstruction !== undefined ? { isBuilding: underConstruction } : {}),
        // 传送门组件列表：全量行始终携带（null 或数组），透传给 applyChange 整体替换
        ...(item.portals !== undefined ? { portals: item.portals } : {}),
      },
      nowMs,
    );
  }
}

/**
 * REST 建筑列表入表（chunk view）：统一走 applyChange 的建筑分支（与按 ID 拉到的建筑行
 * 同一条写入路径——施工态/炮塔朝向/血盾上限的保留语义、interp 炮塔记录、类型变更
 * 防御都在那里）。详情槽位缺席归一为 null。
 */
export function ingestBuildings(list: OcBuilding[], nowMs: number = performance.now()): void {
  for (const item of list) {
    applyChange(
      {
        id: item.id,
        typeName: item.typeName,
        kind: "set",
        dimensionId: item.dimensionId,
        x: item.x,
        y: item.y,
        width: item.width,
        height: item.height,
        health: item.health,
        shield: item.shield,
        ...(item.team !== undefined ? { team: item.team } : {}),
        ...(item.turretRotation !== undefined ? { turretRotation: item.turretRotation } : {}),
        ...(item.maxHealth !== undefined ? { maxHealth: item.maxHealth } : {}),
        ...(item.maxShield !== undefined ? { maxShield: item.maxShield } : {}),
        ...(item.ownerId !== undefined ? { ownerId: item.ownerId } : {}),
        isBuilding: isBuildingOf(item) === true,
        factory: item.factory ?? null,
        inventories: item.inventories ?? null,
        ...(item.portals !== undefined ? { portals: item.portals } : {}),
      },
      nowMs,
    );
  }
}

/**
 * WS snapshot 帧入表（subscribe 订阅帧的即时回应）：先清掉该维度旧实体再整体重放。
 * 清理必要的场景：服务端重启/重连后补发的快照、页面未刷新时重复订阅——旧 Map 里可能
 * 残留早已消亡的实体（订阅前服务端不会为它们推 remove）。被清条目按 entity-update 的
 * remove 路径同款善后（订单快照/详情/插值/选中态），防止面板读到幽灵数据；建筑表不动
 * （契约快照只带实体，建筑仍由 chunk REST 与增量帧维护，实体写入路径自带 buildings 互斥清理）。
 * 随后逐条走 ingestEntities = applyChange("set")：radius 兜底、interp.ensure 首见即落位
 * （显示坐标直接取服务端位置，无飞入动画），即快照实体视为"已存在"而非新增。
 */
export function applySnapshot(dimensionId: number, list: OcEntity[], nowMs: number): void {
  for (const [id, entity] of entities) {
    if (entity.dimensionId !== dimensionId) continue;
    entities.delete(id);
    buildings.delete(id);
    orderSnapshots.delete(id);
    componentOrderSnapshots.delete(id);
    entityDetails.delete(id);
    interp.drop(id);
    removeSelected(id);
  }
  // 快照只带实体：旧订阅留下的子弹行不能撑到下一帧 bullets 才消失
  clearBullets(dimensionId);
  ingestEntities(list, nowMs);
}

/* ---------- 传送门 ---------- */

/**
 * chunk view 的传送门列表入表（upsert）：视野区块拉取时随视图顺带维护；
 * 拆门只由 portal-update 的 remove 帧负责（视图不带删除语义）。
 */
export function ingestPortals(list: OcPortal[]): void {
  if (list.length === 0) return;
  for (const portal of list) {
    portals.set(portal.id, portal);
    // 视图顺带的流量也当样本入 flow（已有记录且值相同则不打断滑动；帧通道才是权威）
    flow.applyFlow(portal.id, portal.flow, performance.now());
  }
  uiVersion.value++;
}

/** portal-update 帧入表：add/set upsert 一扇门，remove 拆除 */
export function applyPortalUpdate(frame: OcPortalUpdateFrame, nowMs: number): void {
  if (frame.kind === "remove") {
    portals.delete(frame.id);
    flow.dropFlow(frame.id);
    // 拆门联动清选中（同 id 的实体/建筑优先，不误清）
    if (!entities.has(frame.id) && !buildings.has(frame.id)) removeSelected(frame.id);
    bumpUi(nowMs);
  } else {
    portals.set(frame.id, {
      id: frame.id,
      typeName: frame.typeName,
      dimensionId: frame.dimensionId,
      x: frame.x,
      y: frame.y,
      destinationDimensionId: frame.destinationDimensionId,
      destinationX: frame.destinationX,
      destinationY: frame.destinationY,
      // 流量随帧替换（变了才发帧；每 20 tick 服务端整体重发一次 set 自愈）；
      // 显示值不直接用它：见 flow.ts（样本间匀速滑动）
      flow: frame.flow ?? null,
      maxFlow: frame.maxFlow ?? null,
    });
    flow.applyFlow(frame.id, frame.flow, nowMs);
  }
  bumpUi(nowMs);
}

/* ---------- 订单帧 ---------- */

export function applyOrderUpdate(frame: OcOrderUpdateFrame, nowMs: number): void {
  // 帧不带 pending 列表：沿用该队列已知的排队（REST 快照只有实体自身队列带）
  const snapshot: OcOrderSnapshot = {
    current: frame.current,
    progress: frame.progress,
    fraction: frame.fraction,
    state: frame.state,
    // 暂停是队列的状态：优先读帧的队列级字段（current 为 null 的空队列/纯排队也带得到），
    // 旧服务端没有该字段时退回 current 上的镜像
    paused: frame.paused ?? frame.current?.paused === true,
    pending: [],
  };
  if (frame.hostKind === "entity") {
    orderSnapshots.set(frame.hostId, {
      ...snapshot,
      pending: orderSnapshots.get(frame.hostId)?.pending ?? [],
    });
  } else {
    // factory（hostId = 工厂组件 id）与 builder（建造者队列：#8 建造光束/面板建造订单的
    // 数据源）都是组件队列，进 componentOrderSnapshots——此前 factory 帧被整帧丢弃，
    // builder 帧又与实体自身队列同表互相覆盖，面板上「生产/建造任务」看不见
    const previous = componentOrderSnapshots.get(frame.hostId);
    componentOrderSnapshots.set(frame.hostId, {
      ...snapshot,
      pending: previous?.pending ?? [],
    });
  }
  bumpUi(nowMs);
}

export function setOrderSnapshot(entityId: number, snapshot: OcOrderSnapshot): void {
  orderSnapshots.set(entityId, snapshot);
  uiVersion.value++;
}

/**
 * 组件队列（工厂 / 建造臂）快照的周期校验入口（orders.refreshComponent）：key 与帧一致——
 * 建造臂按宿主实体 id、工厂按工厂组件 id。REST 快照带 pending 列表而帧不带，这里整份替换
 * （set 语义：队列清空后排队数也随之归零，不依赖别的 remove）
 */
export function setComponentOrderSnapshot(key: number, snapshot: OcOrderSnapshot): void {
  componentOrderSnapshots.set(key, snapshot);
  uiVersion.value++;
}

/* ---------- 选择 ---------- */

export function isSelected(id: number): boolean {
  return selectedIds.value.includes(id);
}

export function selectOnly(ids: number[]): void {
  selectedIds.value = ids;
  uiVersion.value++;
}

export function toggleSelected(id: number): void {
  selectedIds.value = isSelected(id)
    ? selectedIds.value.filter((existing) => existing !== id)
    : [...selectedIds.value, id];
  uiVersion.value++;
}

export function removeSelected(id: number): void {
  if (!isSelected(id)) return;
  selectedIds.value = selectedIds.value.filter((existing) => existing !== id);
  uiVersion.value++;
}

export function clearSelection(): void {
  selectedIds.value = [];
  uiVersion.value++;
}

/** 选中建筑表项（实体优先命中，建筑次之） */
export function selectedBuildingIds(): number[] {
  return selectedIds.value.filter((id) => buildings.has(id));
}

/** 选中 id 是否还对应一个本地对象（实体 / 建筑 / 已放置的传送门三表任一命中） */
export function isLiveSelectedId(id: number): boolean {
  return entities.has(id) || buildings.has(id) || portals.has(id);
}

/** 已放置传送门的 2×2 足迹是否覆盖世界点（锚点 x/y = 左上角） */
export function portalCovers(portal: GamePortal, wx: number, wy: number): boolean {
  return (
    wx >= portal.x &&
    wx < portal.x + PORTAL_FOOTPRINT &&
    wy >= portal.y &&
    wy < portal.y + PORTAL_FOOTPRINT
  );
}

/* ---------- 维度切换 ---------- */

export function switchDimension(dimensionId: number): void {
  if (dimensionId === currentDimensionId.value) return;
  currentDimensionId.value = dimensionId;
  // 维度切换 = 换一套世界内容：清表（chunk 缓存由 chunks 模块按维度分键自清；
  // 传送门按维度标记但一起清，新维度的门由 chunk view 重新喂入）
  entities.clear();
  buildings.clear();
  orderSnapshots.clear();
  componentOrderSnapshots.clear();
  entityDetails.clear();
  portals.clear();
  bullets.clear();
  interp.reset();
  flow.resetFlow();
  clearSelection();
}

/* ---------- 登出清理 ---------- */

export function resetWorld(): void {
  entities.clear();
  buildings.clear();
  orderSnapshots.clear();
  componentOrderSnapshots.clear();
  entityDetails.clear();
  portals.clear();
  bullets.clear();
  interp.reset();
  flow.resetFlow();
  clearSelection();
  buildPlacing.value = null;
  pendingTransfer.value = null;
  playerId.value = null;
}
