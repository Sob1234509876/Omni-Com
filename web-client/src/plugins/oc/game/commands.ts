import { i18n } from "../../../i18n";
import { sendCommand } from "../api/oc";
import type { OcCommandPayload } from "../api/types";
import { debugToast, showError, showWarning } from "../errors";
import {
  buildings,
  entities,
  selectedIds,
  currentDimensionId,
  entityDetails,
  portals,
  clearSelection,
  isLiveSelectedId,
  selectOnly,
} from "./state";
import { capsOfType } from "./registry";

/**
 * 命令派发：所有玩家命令走 POST /private/oc/command（OcApiCommand JSON）。批量语义 =
 * 对「可执行该命令的选择」逐个发送（不能执行的跳过：服务端校验拒绝时静默，
 * 全部失败才 toast）。debug 模式下弹「已发送/已受理/批量受理数」的任务流转 toast
 * （诊断信息，normal 模式保持安静），错误 toast 两种模式都弹。
 */

/** 选中集合里的实体（不含建筑） */
function selectedEntities(): number[] {
  return selectedIds.value.filter((id) => entities.has(id));
}

/**
 * 命令入口的选中体检：selectedIds 可能残留已从实体/建筑/传送门表消失的死 id（历史
 * remove 帧 / 页面状态残留），此前表现为过滤后无实体可命令时整条命令静默——既无成功
 * 提示也无失败提示。全部是死 id → 警告并清空选中；部分失效 → 剔除死 id（活单位照发、
 * 建筑/传送门选中保留）并警告跳过条数。返回可命令的实体 id（不含建筑与传送门）。
 */
function pruneSelection(): number[] {
  const units = selectedEntities();
  const dead = selectedIds.value.filter((id) => !isLiveSelectedId(id));
  if (dead.length === 0) return units;
  if (units.length === 0 && selectedIds.value.some((id) => isLiveSelectedId(id))) {
    // 只剔死 id，活着的建筑/传送门保留选中（它们不可命令，但不是失效）
    selectOnly(selectedIds.value.filter((id) => isLiveSelectedId(id)));
    showWarning(i18n.global.t("oc.game.command.selectionStale", { count: dead.length }));
    return [];
  }
  if (units.length === 0) {
    showWarning(i18n.global.t("oc.game.command.selectionInvalid"));
    clearSelection();
    return [];
  }
  showWarning(i18n.global.t("oc.game.command.selectionStale", { count: dead.length }));
  selectOnly(selectedIds.value.filter((id) => !dead.includes(id)));
  return units;
}

/** 单条命令发送 + 回显 toast（swallow=true 时错误静默返回 false） */
async function issue(
  type: string,
  payload: OcCommandPayload,
  swallow: boolean,
): Promise<boolean> {
  try {
    const command = await sendCommand(type, payload);
    // 用户要求关闭命令回显 toast：normal 模式由选中态/画面变化直接可见；debug 模式
    // 弹「已受理」流转信息，错误仍有 showError（两种模式都弹）
    debugToast(i18n.global.t("oc.game.command.accepted", { typeLabel: typeLabel(type) }));
    return true;
  } catch (error) {
    if (!swallow) showError(error);
    return false;
  }
}

/**
 * 批量：逐实体发同型命令，debug 模式聚合一流转 toast；返回成功条数。append = 命令 JSON
 * 顶层的追加开关（缺省 false = 打断当前队列；Shift+右键 = true，追加到队尾）。
 * explicitIds：调用方已经筛好的目标列表（BOARD 需要排除载具自身）；缺省 = 当前选中实体。
 */
async function issueBatch(
  type: string,
  make: (entityId: number) => OcCommandPayload,
  append: boolean = false,
  explicitIds?: number[],
): Promise<number> {
  const ids = explicitIds ?? pruneSelection();
  if (ids.length === 0) return 0;
  let accepted = 0;
  let firstError: unknown = null;
  await Promise.all(
    ids.map(async (entityId) => {
      try {
        const command = await sendCommand(type, { ...make(entityId), append });
        // 用户要求关闭批量回显 toast（多实体时刷屏）；失败路径的 showError 保留
        accepted++;
      } catch (error) {
        firstError = firstError ?? error;
      }
    }),
  );
  debugToast(
    i18n.global.t("oc.game.command.batch", {
      typeLabel: typeLabel(type),
      sent: ids.length,
      accepted,
    }),
  );
  if (accepted === 0 && firstError !== null) {
    showError(firstError);
  }
  return accepted;
}

/** 命令类型的展示名（oc.command.typeLabel 翻译表；未知类型回退 wire 名） */
function typeLabel(type: string): string {
  return i18n.global.t(`oc.command.typeLabel.${type}`, type);
}

/* ---------- 移动 / 攻击 ---------- */

/**
 * 右键空地：全体可移动者 MOVE（建筑跳过）。append 缺省 false = 打断当前所有移动任务；
 * Shift+右键 = true，追加到队尾
 */
export function commandMove(x: number, y: number, append: boolean = false): void {
  const ids = pruneSelection();
  if (ids.length === 0) return;
  const first = ids[0];
  if (first !== undefined && ids.length === 1) {
    void issue("move", { entityId: first, dimensionId: currentDimensionId.value, x, y, append }, false);
    return;
  }
  // 多单位：一条 MOVE_GROUP，服务端按经典 RTS 方阵给每个单位分各自的落脚格（槽位落在可通行格上），
  // 行军保持阵型、到达时按阵型站好，不会全部挤在点击的那一格。
  void issue("move-group", { entityIds: ids, dimensionId: currentDimensionId.value, x, y, append }, false);
}

/**
 * 右键敌方实体：全体对目标 ATTACK（攻击槽位 = entityId + dimensionId + x + y）。
 * append 语义同 commandMove
 */
export function commandAttack(targetId: number, append: boolean = false): void {
  const target = entities.get(targetId) ?? buildings.get(targetId);
  if (target === undefined) return;
  void issueBatch("attack", (entityId) => ({
    entityId,
    dimensionId: currentDimensionId.value,
    x: target.x,
    y: target.y,
  }), append);
}

/** PORTAL：单个实体直接走进已放置的传送门（componentId = 传送门实例 id，距离门槛在 UI 层） */
export function commandPortal(entityId: number, portalComponentId: number): void {
  void issue("portal", {
    entityId,
    componentId: portalComponentId,
  }, false);
}

/**
 * ENTER_PORTAL：右键命中传送门（已放置的门 / 带传送门组件的单位）时发——选中的实体先
 * 走到门边，到达后传送（entityIds = 选中的实体，建筑不传送；portalId = 已放置门用门
 * 自己的 OcPortal.id，带传送门组件的单位用 portals[0].id）。append 语义同 commandMove。
 */
export function commandEnterPortal(portalId: number, append: boolean = false): void {
  const ids = pruneSelection();
  if (ids.length === 0) return;
  void issue("enter-portal", { entityIds: ids, portalId, append }, false);
}

/** 双击空地：全体 ATTACK_MOVE（append 语义同 commandMove） */
export function commandAttackMove(x: number, y: number, append: boolean = false): void {
  const ids = pruneSelection();
  if (ids.length === 0) return;
  const first = ids[0];
  if (first !== undefined && ids.length === 1) {
    void issue("attack-move", { entityId: first, dimensionId: currentDimensionId.value, x, y, append }, false);
    return;
  }
  // 多单位攻击移动：同一套阵型槽位，orders 为 ATTACK_MOVE（路上遇敌照打），到达仍按阵型站好。
  void issue("move-group", {
    entityIds: ids, dimensionId: currentDimensionId.value, x, y, append, attackMove: true,
  }, false);
}

/* ---------- 生产 / 训练（工厂组件） ---------- */

/** 工厂组件 id：实体/建筑实例详情优先（建筑详情在 buildings 表条目上），回退实体 id 本身 */
function factoryComponentId(entityId: number): number {
  return (
    entityDetails.get(entityId)?.factory?.id ??
    buildings.get(entityId)?.factory?.id ??
    entityId
  );
}

/** 建造者组件 id：实体详情的 builder 槽位优先，回退实体 id 本身 */
function builderComponentId(entityId: number): number {
  return entityDetails.get(entityId)?.builder?.id ?? entityId;
}

/**
 * PRODUCE：factoryId 是工厂组件实例 id（多工厂实体按面板子段显式寻址）；amount =
 * batchSize 或输入值（natural 字符串）
 */
export function commandProduce(
  entityId: number,
  factoryId: number,
  recipeName: string,
  amount: string,
): void {
  void issue("produce", {
    componentId: factoryId,
    recipeName,
    amount,
  }, false);
}

/** TRAIN：同 PRODUCE，按显式 factoryId 寻址 */
export function commandTrain(entityId: number, factoryId: number, recipeName: string): void {
  void issue("train", {
    componentId: factoryId,
    recipeName,
  }, false);
}


/**
 * BOARD：把选中的其他实体送进目标载具（componentId = carrier 组件实例 id）。载具自身
 * 即使被选中也不算乘员——注意要排除的是载具的实体 id（carrierOwnerId），不是 carrier
 * 组件 id（两者不同；排错 id 会让卡车给自己发 BOARD，服务端会拒绝）。服务端一次 BOARD
 * 只收一个 entityId，所以每个乘员发一条。右键点带 carrier 的非敌对实体（见 input.ts）
 * 与面板「登车」按钮都走这里。
 */
export function commandBoard(carrierId: number, carrierOwnerId: number): void {
  const riders = pruneSelection().filter((id) => id !== carrierOwnerId);
  if (riders.length === 0) return;
  void issueBatch("board", (entityId) => ({ entityId, componentId: carrierId }), false, riders);
}

/**
 * DEBARK：让载具的乘员全部下车（componentId = carrier 组件实例 id；服务端把订单落在载具
 * 实体队列上，所以只需要 carrier id，不需要选中单位）。
 */
export function commandDebark(carrierId: number): void {
  void issue("debark", { componentId: carrierId }, false);
}

/** 转移目标库存 id：对方详情里的第一个库存；未知返回 null（调用方提示） */
export function firstInventoryId(entityId: number): number | null {
  const inventories = entityDetails.get(entityId)?.inventories;
  const first = inventories?.[0];
  return first === undefined ? null : first.id;
}

/** TRANSFER：source=拖起条目的库存，target=对方第一个有空位库存 */
export function commandTransfer(
  sourceInventoryId: number,
  targetInventoryId: number,
  itemName: string,
  amount: string,
): void {
  void issue("transfer", {
    sourceInventoryId,
    targetInventoryId,
    recipeName: itemName,
    amount,
  }, false);
}

/* ---------- 订单队列的暂停/恢复/取消（选中建造者或生产建筑时由面板按钮触发） ---------- */

/** PAUSE_ORDERS：整队列停摆（当前订单冻结、排队不再推进）。componentId = 组件队列（工厂/建造臂）*/
export function commandPauseOrders(entityId: number, componentId?: number): void {
  void issue("pause-orders", componentId === undefined ? { entityId } : { entityId, componentId }, false);
}

/** RESUME_ORDERS：解除暂停，冻结处继续。componentId 同上 */
export function commandResumeOrders(entityId: number, componentId?: number): void {
  void issue("resume-orders", componentId === undefined ? { entityId } : { entityId, componentId }, false);
}

/**
 * CANCEL_ORDERS：清空当前与排队（建造取消 = 拆除工地并全额退款到建造者背包；
 * 生产取消 = 当前批次材料退回建筑库存；排队未开工的直接移除）。
 */
export function commandCancelOrders(entityId: number, componentId?: number): void {
  void issue("cancel-orders", componentId === undefined ? { entityId } : { entityId, componentId }, false);
}

/* ---------- 建造（放置模式结束后由画布左键触发） ---------- */

/**
 * BUILD：显式 builderId 时单发（多建造者实体按面板子段寻址）；缺省对每个选中的
 * 建造者逐个发（componentId = 建造者组件 id）
 */
export function commandBuild(recipeName: string, x: number, y: number, builderId?: number): void {
  if (builderId !== undefined) {
    void issue("build", {
      componentId: builderId,
      recipeName,
      dimensionId: currentDimensionId.value,
      x,
      y,
    }, false);
    return;
  }
  const selected = pruneSelection();
  if (selected.length === 0) return;
  // 只发给带建造臂的选中实体（详情槽位已知时）；槽位全未知（旧服务端）退回全体，由服务端校验
  const withArm = selected.filter((id) => entityDetails.get(id)?.builder !== undefined);
  const builders = withArm.length > 0 ? withArm : selected;
  let accepted = 0;
  let firstError: unknown = null;
  void Promise.all(
    builders.map(async (builderId) => {
      try {
        const command = await sendCommand("build", {
          componentId: builderComponentId(builderId),
          recipeName,
          dimensionId: currentDimensionId.value,
          x,
          y,
        });
        // 用户要求关闭建造回显 toast（同批量路径）
        accepted++;
      } catch (error) {
        firstError = firstError ?? error;
      }
    }),
  ).then(() => {
    debugToast(
      i18n.global.t("oc.game.command.batch", {
        typeLabel: typeLabel("build"),
        sent: builders.length,
        accepted,
      }),
    );
    if (accepted === 0 && firstError !== null) showError(firstError);
  });
}

/**
 * 右键命令总闸（onContextMenu 入口）：先清理死选中（必要时提示），再判断是否还有
 * 可命令的有效实体。空选择 = 静默不放行（现状语义）；全部失效 = 已提示后清空选中。
 */
export function ensureCommandableSelection(): boolean {
  const units = pruneSelection();
  if (units.length > 0) return true;
  // 没有可命令实体而选中集里有传送门：门本身不可命令（只用于查看），给出针对性提示
  if (selectedIds.value.some((id) => portals.has(id))) {
    showWarning(i18n.global.t("oc.game.command.portalNotCommandable"));
  }
  return false;
}

/** 类型是否疑似工厂（面板「生产/训练」渲染开关；实例详情到达后以详情为准） */
export function looksLikeFactory(typeName: string): boolean {
  return capsOfType(typeName).factory !== undefined;
}
