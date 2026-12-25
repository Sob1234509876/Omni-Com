import { ref } from "vue";
import type {
  OcBootstrap,
  OcBuilding,
  OcCarrierDetail,
  OcBuilderDetail,
  OcDimension,
  OcEntity,
  OcEntityChangeLine,
  OcFactoryDetail,
  OcInventoryDetail,
  OcMovementDelta,
  OcOrderSnapshot,
  OcOrderSummary,
  OcOrderUpdateFrame,
  OcPortal,
  OcPortalUpdateFrame,
} from "../api/types";
import {
  DEFAULT_ENTITY_RADIUS,
  TELEPORT_SNAP_TILES,
  VERIFICATION_MAX_DRIFT,
  VERIFICATION_TRUST_MS,
} from "./constants";
import { entityKinematics, rotationSpeedOf } from "./registry";
import * as interp from "./interp";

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
   * factory/carrier/builder.id 与 inventories[].id 是 PRODUCE/TRAIN/BUILD/DEBARK/
   * TRANSFER 等命令真正执行的组件槽位 id，面板段落与命令 payload 都按它取 */
  factory: OcFactoryDetail | null;
  carrier: OcCarrierDetail | null;
  inventories: OcInventoryDetail[] | null;
  builder: OcBuilderDetail | null;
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
}

/** 游戏内传送门（= OcServerApiPortal；锚点瓦片整数坐标，目的地未配对时三槽位 null） */
export type GamePortal = OcPortal;

/** 实时实例详情镜像（Factory/Carrier/Inventory/Builder 组件）：实体行详情的二级来源，
 *  与 GameEntity 上的详情槽位同步写入；面板段落优先读实体字段，此处兜底 */
export interface OcEntityDetails {
  factory?: OcFactoryDetail;
  carrier?: OcCarrierDetail;
  inventories?: OcInventoryDetail[];
  builder?: OcBuilderDetail;
  building?: { width: number; height: number };
}

/* ---------- 响应式状态 ---------- */

export const bootstrap = ref<OcBootstrap | null>(null);
export const currentDimensionId = ref(0);
export const playerId = ref<number | null>(null);

/** 选择集（实体 id，含建筑）；数组保序（第一个 = 框选代表） */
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
export const entityDetails = new Map<number, OcEntityDetails>();
/** 已放置的传送门（组件实例 id → 门；chunk view 与 portal-update 帧共同维护） */
export const portals = new Map<number, GamePortal>();

/** 选中实体的订单快照（GET /private/oc/orders 缓存 + order-update 帧热更新） */
export const orderSnapshots = new Map<number, OcOrderSnapshot>();

/** 当前观看的维度名（bootstrap 里查，debug 面板显示） */
export function currentDimension(): OcDimension | null {
  const all = bootstrap.value?.dimensions ?? [];
  return all.find((dimension) => dimension.id === currentDimensionId.value) ?? null;
}

/* ---------- 写入路径（WS 帧 / REST 快照） ---------- */

let lastUiBump = 0;

/**
 * 每实体最近一次收到 movement 增量的时刻（毫秒）：增量流是最新鲜的位置源，250ms
 * 全量校验行的位置在其新鲜窗口内不被采纳（VERIFICATION_TRUST_MS/VERIFICATION_MAX_DRIFT，
 * 见 constants）——校验行在服务端生成时早于最近增量，直接入表会把位置拽回去形成锯齿。
 */
const lastDeltaAt = new Map<number, number>();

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
      isBuilding: line.isBuilding ?? previous?.isBuilding ?? false,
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
    });
    // #3 建筑炮塔进 interp：记录锚在 footprint 中心，转速取注册表（建筑条目同样下发
    // rotationSpeed），turretRotation 绝对样本做最短弧插值/转速预测；render 每帧 tick
    interp.ensure(
      line.id,
      line.x + (line.width ?? 1) / 2,
      line.y + (line.height ?? 1) / 2,
      nowMs,
    );
    interp.setTurnRate(line.id, rotationSpeedOf(line.typeName), nowMs);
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
    const carrier = line.carrier === undefined ? (previous?.carrier ?? null) : line.carrier;
    const inventories =
      line.inventories === undefined ? (previous?.inventories ?? null) : line.inventories;
    const builder = line.builder === undefined ? (previous?.builder ?? null) : line.builder;
    // 位置信任守卫：增量流新鲜（500ms 内有过 movement 增量）且偏差 ≤3 瓦时，校验行的
    // 位置是「生成时刻早于增量的旧值」，不采纳——保留增量已推进的位置，只更新标量与
    // 详情。偏差超过 3 瓦 = 真失步，照常采纳做硬校准。首次出现（previous undefined）
    // 无基线可比，照常落表。
    const deltaFresh = nowMs - (lastDeltaAt.get(line.id) ?? -Infinity) < VERIFICATION_TRUST_MS;
    const drift =
      previous === undefined ? Infinity : Math.hypot(line.x - previous.x, line.y - previous.y);
    const keepDeltaPosition = deltaFresh && drift <= VERIFICATION_MAX_DRIFT;
    const entity: GameEntity = {
      id: line.id,
      typeName: line.typeName,
      dimensionId: line.dimensionId,
      x: keepDeltaPosition && previous !== undefined ? previous.x : line.x,
      y: keepDeltaPosition && previous !== undefined ? previous.y : line.y,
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
      carrier,
      inventories,
      builder,
    };
    entities.set(line.id, entity);
    mirrorDetails(line.id, entity);
    // 换维度或位置跳变 = 传送：丢掉旧插值记录，让显示位置直接落在服务端新位置。
    // 否则记录里留着另一个维度的坐标和「一瞬跨过半张地图」算出来的速度，单位看起来在
    // 原地抽搐或朝错误方向漂移。信任守卫生效时位置未回退，插值记录照常保留（无跳变）。
    if (
      previous === undefined ||
      previous.dimensionId !== line.dimensionId ||
      Math.hypot(line.x - previous.x, line.y - previous.y) > TELEPORT_SNAP_TILES
    ) {
      interp.drop(line.id);
    }
    // 记录被丢弃/重建（首见或传送）：炮塔样本在 ensure 之后重喂一次，新记录直接落位
    interp.ensure(line.id, line.x, line.y, nowMs);
    // 朝向样本在 ensure 之后喂：记录首见/重建时直接落位，否则做最短弧插值。车体的
    // rotation 与炮塔的 turretRotation 都是全量行的绝对样本（#2 旋转插值 / #3 炮塔）
    interp.applyRotation(line.id, rotation, nowMs);
    interp.applyTurret(line.id, entity.turretRotation, nowMs);
    if (!keepDeltaPosition) {
      interp.applyServer(line.id, line.x, line.y, nowMs);
    } else if (previous !== undefined && Math.hypot(line.x - previous.x, line.y - previous.y) > 0) {
      // 守卫生效且服务端与本地仍有偏差：偏差在容忍内，静默吸收进校准（不移动表内
      // 位置，但把偏差告知 interp 做软校准——用本地当前位置而非校验行旧位置）。
      interp.applyServer(line.id, entity.x, entity.y, nowMs);
    }
    // 运动学预测：registry 带该类型的运动学参数才启用（无 → interp 内部走纯观测回退）。
    // 传送丢弃记录后由 ensure/applyServer 重建预测态，并按当前订单快照恢复预测目标。
    // #2 转速：注册表带该类型的 rotationSpeed 才启用转向预测（车体/炮塔同值）；
    // registry 晚于实体到达时每行重设，setTurnRate 内部按需切换路径
    interp.setTurnRate(line.id, rotationSpeedOf(line.typeName), nowMs);
    const kinematics = entityKinematics(line.typeName);
    if (kinematics !== null) {
      interp.setKinematics(line.id, kinematics);
    }
    const snapshot = orderSnapshots.get(line.id);
    applyPredictionTarget(line.id, snapshot?.current ?? null, snapshot?.state ?? "running");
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
  entityDetails.delete(id);
  lastDeltaAt.delete(id);
  interp.drop(id);
  removeSelected(id);
  bumpUi(nowMs);
}

/**
 * movement 帧的增量入表：对已知实体直接把 x/y/rotation 加上增量（旋转按 ±0.5 圈回绕
 * 归一到 [0,1)），并走 interp.applyServer 做预测校准。未知 id 静默忽略——增量包没有
 * 它的基线，250ms 后的全量校准行会以绝对行首次带出。丢一帧 movement 包的后果 = 该
 * 实体位置偏差一个增量，同样由校准行覆盖（自愈模型，见服务端基线注释）。
 */
export function applyMovementDeltas(deltas: OcMovementDelta[], nowMs: number): void {
  for (const [id, dx, dy, dr] of deltas) {
    const entity = entities.get(id);
    if (entity === undefined) continue;
    entity.x += dx;
    entity.y += dy;
    entity.rotation = (((entity.rotation + dr) % 1) + 1) % 1;
    lastDeltaAt.set(id, nowMs);
    interp.applyServer(id, entity.x, entity.y, nowMs);
    interp.applyRotationDelta(id, dr);
    bumpUi(nowMs);
  }
}

/** entity-changed 帧的 removed 列表：与 remove 变更行同款清理 */
export function applyRemovals(ids: number[], nowMs: number): void {
  for (const id of ids) {
    removeEntityEverywhere(id, nowMs);
  }
}

/** 实体行详情 → entityDetails 镜像（二级来源；四个槽位全空 = 组件已消失，清条目） */
function mirrorDetails(id: number, entity: GameEntity): void {
  if (
    entity.factory === null &&
    entity.carrier === null &&
    entity.inventories === null &&
    entity.builder === null
  ) {
    entityDetails.delete(id);
    return;
  }
  entityDetails.set(id, {
    ...(entity.factory !== null ? { factory: entity.factory } : {}),
    ...(entity.carrier !== null ? { carrier: entity.carrier } : {}),
    ...(entity.inventories !== null ? { inventories: entity.inventories } : {}),
    ...(entity.builder !== null ? { builder: entity.builder } : {}),
  });
}

/** REST 快照入表（entities 拉取/snapshot 帧；组件详情槽位随行带进 applyChange） */
export function ingestEntities(list: OcEntity[], nowMs: number): void {
  for (const item of list) {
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
        carrier: item.carrier ?? null,
        inventories: item.inventories ?? null,
        builder: item.builder ?? null,
        // 行上的可选字段原样透传（undefined = 未变保留已有值）：阵营/炮塔朝向/血盾
        // 上限是选中圈色、炮塔绘制与血条的数据源，施工态标记决定建筑半透明
        ...(item.team !== undefined ? { team: item.team } : {}),
        ...(item.turretRotation !== undefined ? { turretRotation: item.turretRotation } : {}),
        ...(item.maxHealth !== undefined ? { maxHealth: item.maxHealth } : {}),
        ...(item.maxShield !== undefined ? { maxShield: item.maxShield } : {}),
        ...(item.ownerId !== undefined ? { ownerId: item.ownerId } : {}),
        ...(item.isBuilding !== undefined ? { isBuilding: item.isBuilding } : {}),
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
        isBuilding: item.isBuilding === true,
        factory: item.factory ?? null,
        inventories: item.inventories ?? null,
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
    entityDetails.delete(id);
    interp.drop(id);
    removeSelected(id);
  }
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
  }
  uiVersion.value++;
}

/** portal-update 帧入表：add/set upsert 一扇门，remove 拆除 */
export function applyPortalUpdate(frame: OcPortalUpdateFrame, nowMs: number): void {
  if (frame.kind === "remove") {
    portals.delete(frame.id);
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
    });
  }
  bumpUi(nowMs);
}

/* ---------- 订单帧 ---------- */

export function applyOrderUpdate(frame: OcOrderUpdateFrame, nowMs: number): void {
  if (frame.hostKind !== "entity" && frame.hostKind !== "builder") {
    bumpUi(nowMs);
    return;
  }
  // #8 建造订单挂在建造者的队列上（hostKind = builder，hostId = 建造者实体 id）：与
  // entity 队列同表缓存，建造光束按 orderSnapshots 里的 build 订单取施工点
  orderSnapshots.set(frame.hostId, {
    current: frame.current,
    progress: frame.progress,
    fraction: frame.fraction,
    state: frame.state,
    paused: frame.current?.paused === true,
    pending: orderSnapshots.get(frame.hostId)?.pending ?? [],
  });
  applyPredictionTarget(frame.hostId, frame.current, frame.state);
  bumpUi(nowMs);
}

export function setOrderSnapshot(entityId: number, snapshot: OcOrderSnapshot): void {
  orderSnapshots.set(entityId, snapshot);
  applyPredictionTarget(entityId, snapshot.current, snapshot.state);
  uiVersion.value++;
}

/**
 * 当前订单 → 移动预测目标：仅 move/attack-move 且带终点时设置（+0.5 = 服务端 waypoint
 * 走瓦片中心，与 OcEngineMovementSystem 的 snap 一致）；订单完成/失败/清空（current
 * 为 null，或 state 已终态）时清除，预测随即减速停住并贴回服务端位置。
 */
function applyPredictionTarget(
  entityId: number,
  current: OcOrderSummary | null,
  state: OcOrderUpdateFrame["state"],
): void {
  const finished = state === "done" || state === "timeout" || state === "dropped";
  const moving =
    !finished &&
    current !== null &&
    (current.type === "move" || current.type === "attack-move") &&
    current.destinationX !== undefined &&
    current.destinationY !== undefined;
  if (moving && current.destinationX !== undefined && current.destinationY !== undefined) {
    interp.setTarget(entityId, current.destinationX + 0.5, current.destinationY + 0.5);
  } else {
    interp.setTarget(entityId, null, null);
  }
  // #3 炮塔预测目标：攻击订单带 targetId 且目标在表 → 瞄准目标坐标；否则无目标
  // （服务端自动索敌的最近敌对目标客户端不复刻，交 250ms 样本的匀速插值）
  const aiming =
    !finished && current !== null && current.type === "attack" && current.targetId !== undefined
      ? entities.get(current.targetId)
      : undefined;
  if (aiming !== undefined) {
    interp.setTurretTarget(entityId, aiming.x, aiming.y, performance.now());
  } else {
    interp.setTurretTarget(entityId, null, null, performance.now());
  }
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

/* ---------- 维度切换 ---------- */

export function switchDimension(dimensionId: number): void {
  if (dimensionId === currentDimensionId.value) return;
  currentDimensionId.value = dimensionId;
  // 维度切换 = 换一套世界内容：清表（chunk 缓存由 chunks 模块按维度分键自清；
  // 传送门按维度标记但一起清，新维度的门由 chunk view 重新喂入）
  entities.clear();
  buildings.clear();
  orderSnapshots.clear();
  entityDetails.clear();
  portals.clear();
  lastDeltaAt.clear();
  interp.reset();
  clearSelection();
}

/* ---------- 登出清理 ---------- */

export function resetWorld(): void {
  entities.clear();
  buildings.clear();
  orderSnapshots.clear();
  entityDetails.clear();
  portals.clear();
  lastDeltaAt.clear();
  interp.reset();
  clearSelection();
  buildPlacing.value = null;
  pendingTransfer.value = null;
  playerId.value = null;
}
