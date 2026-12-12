import { ref } from "vue";
import type {
  OcBootstrap,
  OcDimension,
  OcEntity,
  OcEntityChangeLine,
  OcOrderSnapshot,
  OcOrderUpdateFrame,
} from "../api/types";
import { DEFAULT_ENTITY_RADIUS } from "./constants";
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
  /** 炮塔朝向（圈）；仅 TURRET_TYPES 维护，其余等于 rotation */
  turretAngle: number;
  health: string;
  shield: string;
  radius: number;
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
}

/** 实时实例详情（Factory/Carrier/Inventory 组件等）——服务端契约并行实现中，
 *  到达时写入 entityDetails 供底部面板渲染；缺席时面板相应区块不渲染 */
export interface OcEntityDetails {
  factory?: { id?: number; batchSize?: string; speedMultiplier?: string };
  carrier?: { cargo?: Array<{ typeName: string; count: number }> };
  inventories?: Array<{
    id: number;
    items?: Array<{ name: string; amount: string }>;
  }>;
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

/** 选中实体的订单快照（GET /private/oc/orders 缓存 + order-update 帧热更新） */
export const orderSnapshots = new Map<number, OcOrderSnapshot>();

/** 当前观看的维度名（bootstrap 里查，debug 面板显示） */
export function currentDimension(): OcDimension | null {
  const all = bootstrap.value?.dimensions ?? [];
  return all.find((dimension) => dimension.id === currentDimensionId.value) ?? null;
}

/* ---------- 写入路径（WS 帧 / REST 快照） ---------- */

let lastUiBump = 0;

/** WS 高频节流：≥250ms 才 bump 一次 uiVersion */
function bumpUi(nowMs: number): void {
  if (nowMs - lastUiBump < 250) return;
  lastUiBump = nowMs;
  uiVersion.value++;
}

/** entity-update 单行：add/set 落表（radius 缺席 0.3 兜底），remove 出表 */
export function applyChange(line: OcEntityChangeLine, nowMs: number): void {
  if (line.kind === "remove") {
    entities.delete(line.id);
    buildings.delete(line.id);
    orderSnapshots.delete(line.id);
    entityDetails.delete(line.id);
    interp.drop(line.id);
    removeSelected(line.id);
    bumpUi(nowMs);
    return;
  }
  if (line.width !== null && line.width !== undefined) {
    // 建筑行：带 width/height 无 rotation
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
    });
    if (previous !== undefined && previous.typeName !== line.typeName) {
      // 理论不发生（建筑类型不变），防御：类型变了把实体表里的旧影清掉；
      // 清实体必须联动清选中，否则 selectedIds 挂死 id（命令入口过滤后静默）
      if (entities.delete(line.id)) removeSelected(line.id);
    }
  } else {
    const previous = entities.get(line.id);
    const rotation = line.rotation ?? previous?.rotation ?? 0;
    const entity: GameEntity = {
      id: line.id,
      typeName: line.typeName,
      dimensionId: line.dimensionId,
      x: line.x,
      y: line.y,
      rotation,
      turretAngle: previous?.turretAngle ?? rotation,
      health: line.health,
      shield: line.shield,
      radius: line.radius ?? previous?.radius ?? DEFAULT_ENTITY_RADIUS,
    };
    entities.set(line.id, entity);
    interp.ensure(line.id, line.x, line.y, nowMs);
    interp.applyServer(line.id, line.x, line.y, nowMs);
    buildings.delete(line.id);
  }
  bumpUi(nowMs);
}

/** REST 快照入表（chunk/entities 拉取结果；WS 帧在其上继续维护） */
export function ingestEntities(
  list: Array<{
    id: number;
    typeName: string;
    dimensionId: number;
    x: number;
    y: number;
    rotation: number;
    health: string;
    shield: string;
    radius?: number;
  }>,
  nowMs: number,
): void {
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
        health: item.health,
        shield: item.shield,
      },
      nowMs,
    );
  }
}

export function ingestBuildings(
  list: Array<{
    id: number;
    typeName: string;
    dimensionId: number;
    x: number;
    y: number;
    width: number;
    height: number;
    health: string;
    shield: string;
  }>,
): void {
  for (const item of list) {
    buildings.set(item.id, { ...item });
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

/* ---------- 订单帧 ---------- */

export function applyOrderUpdate(frame: OcOrderUpdateFrame, nowMs: number): void {
  if (frame.hostKind !== "entity") {
    bumpUi(nowMs);
    return;
  }
  orderSnapshots.set(frame.hostId, {
    current: frame.current,
    progress: frame.progress,
    fraction: frame.fraction,
    state: frame.state,
    pending: orderSnapshots.get(frame.hostId)?.pending ?? [],
  });
  bumpUi(nowMs);
}

export function setOrderSnapshot(entityId: number, snapshot: OcOrderSnapshot): void {
  orderSnapshots.set(entityId, snapshot);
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

/* ---------- 维度切换 ---------- */

export function switchDimension(dimensionId: number): void {
  if (dimensionId === currentDimensionId.value) return;
  currentDimensionId.value = dimensionId;
  // 维度切换 = 换一套世界内容：清表（chunk 缓存由 chunks 模块按维度分键自清）
  entities.clear();
  buildings.clear();
  orderSnapshots.clear();
  entityDetails.clear();
  interp.reset();
  clearSelection();
}

/* ---------- 登出清理 ---------- */

export function resetWorld(): void {
  entities.clear();
  buildings.clear();
  orderSnapshots.clear();
  entityDetails.clear();
  interp.reset();
  clearSelection();
  buildPlacing.value = null;
  pendingTransfer.value = null;
  playerId.value = null;
}
