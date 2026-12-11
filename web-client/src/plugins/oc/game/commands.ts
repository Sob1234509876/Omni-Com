import { i18n } from "../../../i18n";
import { sendCommand } from "../api/oc";
import type { OcCommandPayload } from "../api/types";
import { showError, showInfo } from "../errors";
import {
  buildings,
  entities,
  selectedIds,
  currentDimensionId,
  entityDetails,
} from "./state";
import { capsOfType } from "./registry";

/**
 * 命令派发：所有玩家命令走 POST /private/oc/command（OcApiCommand JSON）。批量语义 =
 * 对「可执行该命令的选择」逐个发送（不能执行的跳过：服务端校验拒绝时静默，
 * 全部失败才 toast）。成功回显按批次聚合成一条 toast。
 */

/** 选中集合里的实体（不含建筑） */
function selectedEntities(): number[] {
  return selectedIds.value.filter((id) => entities.has(id));
}

/** 单条命令发送 + 回显 toast（swallow=true 时错误静默返回 false） */
async function issue(
  type: string,
  payload: OcCommandPayload,
  swallow: boolean,
): Promise<boolean> {
  try {
    const command = await sendCommand(type, payload);
    showInfo(i18n.global.t("oc.command.echoed", { id: command.id }));
    return true;
  } catch (error) {
    if (!swallow) showError(error);
    return false;
  }
}

/** 批量：逐实体发同型命令，回显聚合成一条；返回成功条数 */
async function issueBatch(
  type: string,
  make: (entityId: number) => OcCommandPayload,
): Promise<number> {
  const ids = selectedEntities();
  if (ids.length === 0) return 0;
  let accepted = 0;
  let firstError: unknown = null;
  await Promise.all(
    ids.map(async (entityId) => {
      try {
        const command = await sendCommand(type, make(entityId));
        // 回显只聚合一次，避免多实体多 toast 刷屏
        if (accepted === 0) {
          showInfo(
            i18n.global.t("oc.command.echoedBatch", {
              id: command.id,
              count: ids.length,
              type: i18n.global.t(`oc.command.typeLabel.${type}`),
            }),
          );
        }
        accepted++;
      } catch (error) {
        firstError = firstError ?? error;
      }
    }),
  );
  if (accepted === 0 && firstError !== null) {
    showError(firstError);
  }
  return accepted;
}

/* ---------- 移动 / 攻击 ---------- */

/** 右键空地：全体可移动者 MOVE（建筑跳过） */
export function commandMove(x: number, y: number): void {
  void issueBatch("move", (entityId) => ({
    entityId,
    dimensionId: currentDimensionId.value,
    x,
    y,
  }));
}

/** 右键敌方实体：全体对目标 ATTACK（攻击槽位 = entityId + dimensionId + x + y） */
export function commandAttack(targetId: number): void {
  const target = entities.get(targetId) ?? buildings.get(targetId);
  if (target === undefined) return;
  void issueBatch("attack", (entityId) => ({
    entityId,
    dimensionId: currentDimensionId.value,
    x: target.x,
    y: target.y,
  }));
}

/** 双击空地：全体 ATTACK_MOVE */
export function commandAttackMove(x: number, y: number): void {
  void issueBatch("attack-move", (entityId) => ({
    entityId,
    dimensionId: currentDimensionId.value,
    x,
    y,
  }));
}

/* ---------- 生产 / 训练（工厂组件） ---------- */

/** 工厂组件 id：实例详情优先（服务端并行契约），回退实体 id 本身 */
function factoryComponentId(entityId: number): number {
  const details = entityDetails.get(entityId);
  return details?.factory?.id ?? entityId;
}

/** PRODUCE：代表性实体发起点，amount = batchSize 或输入值（natural 字符串） */
export function commandProduce(entityId: number, recipeName: string, amount: string): void {
  void issue("produce", {
    componentId: factoryComponentId(entityId),
    recipeName,
    amount,
  }, false);
}

/** TRAIN：配方经实体配方注册表解析（不发 unitName） */
export function commandTrain(entityId: number, recipeName: string): void {
  void issue("train", {
    componentId: factoryComponentId(entityId),
    recipeName,
  }, false);
}

/* ---------- 卸下 / 转移（库存组件） ---------- */

/** UNLOAD：过滤槽位全部可选 → 只发 entityId（卸全部） */
export function commandUnload(entityId: number): void {
  void issue("unload", { entityId }, false);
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

/* ---------- 建造（放置模式结束后由画布左键触发） ---------- */

/** BUILD：对每个选中的建造者逐个发（componentId = 建造者实体 id） */
export function commandBuild(recipeName: string, x: number, y: number): void {
  const builders = selectedEntities();
  if (builders.length === 0) return;
  let accepted = 0;
  let firstError: unknown = null;
  void Promise.all(
    builders.map(async (builderId) => {
      try {
        const command = await sendCommand("build", {
          componentId: builderId,
          recipeName,
          dimensionId: currentDimensionId.value,
          x,
          y,
        });
        if (accepted === 0) {
          showInfo(i18n.global.t("oc.command.echoed", { id: command.id }));
        }
        accepted++;
      } catch (error) {
        firstError = firstError ?? error;
      }
    }),
  ).then(() => {
    if (accepted === 0 && firstError !== null) showError(firstError);
  });
}

/** 能力判定（右键移动可执行性近似）：有实体（非建筑）即可尝试 move/attack */
export function hasMoveableSelection(): boolean {
  return selectedEntities().length > 0;
}

/** 类型是否疑似工厂（面板「生产/训练」渲染开关；实例详情到达后以详情为准） */
export function looksLikeFactory(typeName: string): boolean {
  return capsOfType(typeName).factory !== undefined;
}
