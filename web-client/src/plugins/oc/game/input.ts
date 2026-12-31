import type { Camera } from "./camera";
import { DRAG_THRESHOLD_PX, HOSTILE_TYPES } from "./constants";
import {
  buildPlacing,
  clearSelection,
  currentDimensionId,
  entities,
  buildings,
  pendingTransfer,
  playerId,
  portalCovers,
  portals,
  selectOnly,
  selectedIds,
  toggleSelected,
} from "./state";
import type { GameBuilding, GameEntity } from "./state";
import { creativeEnabled, creativePlacing, creativeKillAt, placeCreativeAt } from "./creative";
import { commandAttack, commandAttackMove, commandBoard, commandBuild, commandEnterPortal, commandMove, ensureCommandableSelection, firstInventoryId, commandTransfer } from "./commands";
import { mouseScreen } from "./debug";
import { i18n } from "../../../i18n";
import { showInfo } from "../errors";

/**
 * 画布输入：左键点击命中选择（shift 加选；实体 > 传送门 > 建筑）、左键拖拽框选、
 * 右键 MOVE/ATTACK/BOARD/ENTER_PORTAL（Shift = 追加不打断；点到带载具的非敌对实体且
 * 选中了其他单位 = 让它们登车）、
 * 左键双击空地 ATTACK_MOVE、滚轮以鼠标为中心缩放、边缘滚动状态采集、
 * 建造放置模式（下一左键发 BUILD）、创造放置模式（左键即时落成/生成，右键 Esc 取消；
 * 创造模式下右键目标 = 即时移除）、库存条目 HTML5 拖放到画布单位/建筑 → TRANSFER。
 * 相机键盘滚动由 window 级 keydown/keyup 采集（pressKeys），渲染循环消费：
 * 方向键与 WASD 两套并存，按住 Control 的加速在消费处判断（keys 集合里跟踪 "Control"）。
 */

/** WASD 平移键（归一化小写；方向键并存的另一套键位） */
const PAN_KEYS: ReadonlySet<string> = new Set(["w", "a", "s", "d"]);

/**
 * 键位归一：字母键的 event.key 随 Shift/CapsLock 变大小写，统一转小写再入集合
 * （keyup 用同一规则删除，否则 Shift+W 按下的 "W" 松开成 "w" 会删不掉）。
 */
function normalizedKey(event: KeyboardEvent): string {
  return event.key.length === 1 ? event.key.toLowerCase() : event.key;
}

export interface DragBox {
  x0: number;
  y0: number;
  x1: number;
  y1: number;
}

export interface GameInput {
  /** 鼠标屏幕坐标与是否在画布内（边缘滚动依据） */
  mouseX: number;
  mouseY: number;
  inside: boolean;
  /** 左键框选（拖动进行中），null = 无 */
  dragBox: DragBox | null;
  /** 方向键/WASD 按住集合（渲染循环换算相机平移；"Control" 也入集合作加速标记） */
  keys: Set<string>;
  detach: () => void;
}

export function attachGameInput(
  canvas: HTMLCanvasElement,
  camera: Camera,
  view: () => { width: number; height: number },
): GameInput {
  const input: GameInput = {
    mouseX: 0,
    mouseY: 0,
    inside: false,
    dragBox: null,
    keys: new Set(),
    detach: () => undefined,
  };
  let pressing = false;
  let pressMoved = false;
  let pressX = 0;
  let pressY = 0;
  /** 延迟清空（点空地先不立刻清，给双击 ATTACK_MOVE 留窗口） */
  let pendingClear: { timer: number } | null = null;

  function cancelPendingClear(): void {
    if (pendingClear === null) return;
    window.clearTimeout(pendingClear.timer);
    pendingClear = null;
  }

  const worldOf = (sx: number, sy: number): { x: number; y: number } => {
    const { width, height } = view();
    return {
      x: camera.screenToWorldX(sx, width),
      y: camera.screenToWorldY(sy, height),
    };
  };

  /** 实体命中：距离 ≤ radius + 0.2，取最近者（仅当前维度） */
  function hitEntity(wx: number, wy: number): number | null {
    let bestId: number | null = null;
    let bestDist = Number.POSITIVE_INFINITY;
    const dimension = currentDimensionId.value;
    for (const entity of entities.values()) {
      if (entity.dimensionId !== dimension) continue;
      const dist = Math.hypot(entity.x - wx, entity.y - wy);
      if (dist <= entity.radius + 0.2 && dist < bestDist) {
        bestId = entity.id;
        bestDist = dist;
      }
    }
    return bestId;
  }

  /** 建筑占地命中（整数瓦片 footprint） */
  function hitBuilding(wx: number, wy: number): number | null {
    const dimension = currentDimensionId.value;
    const tx = Math.floor(wx);
    const ty = Math.floor(wy);
    for (const building of buildings.values()) {
      if (building.dimensionId !== dimension) continue;
      if (
        tx >= building.x &&
        tx < building.x + building.width &&
        ty >= building.y &&
        ty < building.y + building.height
      ) {
        return building.id;
      }
    }
    return null;
  }

  /** 已放置传送门命中：2×2 足迹覆盖点击瓦片（锚点 = 左上角；仅当前维度） */
  function hitPortal(wx: number, wy: number): number | null {
    const dimension = currentDimensionId.value;
    for (const portal of portals.values()) {
      if (portal.dimensionId !== dimension) continue;
      if (portalCovers(portal, wx, wy)) return portal.id;
    }
    return null;
  }

  /**
   * 右键点到的传送门组件 id：已放置的门用门自己的 id；带传送门组件的实体/建筑用
   * portals[0].id；都不是 = null
   */
  function portalTargetAt(wx: number, wy: number): number | null {
    const placedId = hitPortal(wx, wy);
    if (placedId !== null) return placedId;
    const entityId = hitEntity(wx, wy);
    if (entityId !== null) return entities.get(entityId)?.portals?.[0]?.id ?? null;
    const buildingId = hitBuilding(wx, wy);
    if (buildingId !== null) return buildings.get(buildingId)?.portals?.[0]?.id ?? null;
    return null;
  }

  /** 框选：矩形覆盖的实体 + 建筑（矩形按屏幕坐标反算世界包围盒；传送门不进框选） */
  function boxSelect(box: DragBox): void {
    const { width, height } = view();
    const minX = Math.min(box.x0, box.x1);
    const maxX = Math.max(box.x0, box.x1);
    const minY = Math.min(box.y0, box.y1);
    const maxY = Math.max(box.y0, box.y1);
    const wx0 = camera.screenToWorldX(minX, width);
    const wx1 = camera.screenToWorldX(maxX, width);
    const wy0 = camera.screenToWorldY(minY, height);
    const wy1 = camera.screenToWorldY(maxY, height);
    const dimension = currentDimensionId.value;
    const hits: number[] = [];
    for (const entity of entities.values()) {
      if (entity.dimensionId !== dimension) continue;
      if (entity.x >= wx0 && entity.x <= wx1 && entity.y >= wy0 && entity.y <= wy1) {
        hits.push(entity.id);
      }
    }
    for (const building of buildings.values()) {
      if (building.dimensionId !== dimension) continue;
      const bx1 = building.x + building.width;
      const by1 = building.y + building.height;
      if (building.x <= wx1 && bx1 >= wx0 && building.y <= wy1 && by1 >= wy0) {
        hits.push(building.id);
      }
    }
    selectOnly(hits);
  }

  function onMouseDown(event: MouseEvent): void {
    if (event.button !== 0) return;
    const world = worldOf(event.offsetX, event.offsetY);
    // 建造放置模式：下一左键 = BUILD（对所有选中建造者逐个发），随即退出模式
    const recipe = buildPlacing.value;
    if (recipe !== null) {
      commandBuild(recipe, Math.floor(world.x), Math.floor(world.y));
      buildPlacing.value = null;
      return;
    }
    // 创造放置模式：左键 = 即时落成建筑 / 落点生成单位（成功后保持模式，可连续放置；
    // Esc / 右键取消）
    if (creativePlacing.value !== null) {
      placeCreativeAt(Math.floor(world.x), Math.floor(world.y));
      return;
    }
    pressing = true;
    pressMoved = false;
    pressX = event.offsetX;
    pressY = event.offsetY;
  }

  function onMouseMove(event: MouseEvent): void {
    input.mouseX = event.offsetX;
    input.mouseY = event.offsetY;
    input.inside = true;
    mouseScreen.value = { x: event.offsetX, y: event.offsetY, inside: true };
    if (!pressing) return;
    const dx = event.offsetX - pressX;
    const dy = event.offsetY - pressY;
    if (!pressMoved && Math.hypot(dx, dy) > DRAG_THRESHOLD_PX) pressMoved = true;
    if (pressMoved) {
      input.dragBox = { x0: pressX, y0: pressY, x1: event.offsetX, y1: event.offsetY };
    }
  }

  function onMouseUp(event: MouseEvent): void {
    if (event.button !== 0) return;
    const wasPressing = pressing;
    pressing = false;
    if (!wasPressing) return;
    const box = input.dragBox;
    input.dragBox = null;
    if (box !== null) {
      boxSelect(box);
      return;
    }
    const world = worldOf(event.offsetX, event.offsetY);
    // 单击命中优先级：实体 > 传送门 > 建筑（实体站在门前时选到实体）
    const hitId = hitEntity(world.x, world.y) ?? hitPortal(world.x, world.y) ?? hitBuilding(world.x, world.y);
    if (hitId !== null) {
      if (event.shiftKey) toggleSelected(hitId);
      else selectOnly([hitId]);
      return;
    }
    // 点空地（非 shift）：清空选择（延迟 350ms，若随后双击则保留并发 ATTACK_MOVE）；
    // shift 点空地保持选择不变
    if (!event.shiftKey && selectedIds.value.length > 0) {
      cancelPendingClear();
      pendingClear = {
        timer: window.setTimeout(() => {
          clearSelection();
          pendingClear = null;
        }, 350),
      };
    }
  }

  /**
   * 双击单位（实体或建筑共用同一函数）= 选中视野内所有己方同类型单位（替换选择集）。
   * 「同类型」= typeName 相同；「己方」= ownerId 等于本玩家 id（本玩家 id 取化身实体
   * playerId 的 ownerId，化身未知时退化为被双击单位自身的 ownerId；建筑行同样带
   * ownerId）；「视野内」= 锚点屏幕坐标落在视口内（留出与渲染剔除同量的边缘余量，
   * 贴边露出一半的也算），仅当前维度。
   */
  function selectSameTypeOnScreen(kind: "entity" | "building", targetId: number): void {
    const target = kind === "entity" ? entities.get(targetId) : buildings.get(targetId);
    if (target === undefined) return;
    const avatar = playerId.value === null ? undefined : entities.get(playerId.value);
    const selfOwner = avatar?.ownerId ?? target.ownerId;
    const { width, height } = view();
    const ts = camera.tileSize;
    // 剔除余量：实体按半径外扩，建筑按占地对角线外扩
    const marginOf = (item: GameEntity | GameBuilding): number =>
      "radius" in item
        ? Math.max(item.radius * ts, ts) * 2
        : Math.hypot(item.width, item.height) * ts;
    const sameKind: Array<GameEntity | GameBuilding> =
      kind === "entity" ? [...entities.values()] : [...buildings.values()];
    const hits: number[] = [];
    for (const item of sameKind) {
      if (item.dimensionId !== target.dimensionId) continue;
      if (item.typeName !== target.typeName || item.ownerId !== selfOwner) continue;
      const margin = marginOf(item);
      const sx = camera.worldToScreenX(item.x, width);
      const sy = camera.worldToScreenY(item.y, height);
      if (sx < -margin || sx > width + margin || sy < -margin || sy > height + margin) continue;
      hits.push(item.id);
    }
    selectOnly(hits);
  }

  function onContextMenu(event: MouseEvent): void {
    event.preventDefault();
    // 创造放置模式：右键 = 取消放置（同 Esc），不触发任何移动/攻击命令
    if (creativePlacing.value !== null) {
      creativePlacing.value = null;
      return;
    }
    // 创造模式秒杀：右键点到的实体/建筑体直接移除（替代攻击命令；kill 按世界坐标寻址，
    // 与选中集无关——单选/多选/无选都杀右键点中的那一个）。自己的化身跳过（走正常移动语义），
    // 其他玩家化身由服务端拒绝。非创造模式行为不变。
    // Only with an empty selection: a selected unit's right click on a body stays the normal
    // attack order (it walks up and fights); the instant kill is the unselected shortcut.
    if (creativeEnabled.value && selectedIds.value.length === 0) {
      const world = worldOf(event.offsetX, event.offsetY);
      const killTarget = hitEntity(world.x, world.y) ?? hitBuilding(world.x, world.y);
      if (killTarget !== null && killTarget !== playerId.value) {
        creativeKillAt(world.x, world.y);
        return;
      }
    }
    // Shift+右键 = 追加（append，不打断当前队列）；左键的「Shift 加选」是另一颗键，互不相干
    const append = event.shiftKey;
    // 总闸内先做死选中清理（全部失效会提示并清空），再决定是否放行命令
    if (!ensureCommandableSelection()) return;
    const world = worldOf(event.offsetX, event.offsetY);
    const entityId = hitEntity(world.x, world.y);
    if (entityId !== null) {
      const target = entities.get(entityId);
      // 点敌方实体 → 全体对它 ATTACK；点非敌对且带载具的实体 → 选中的其他单位登车；
      // 其余（含自身不带载具的友好单位）仍视作移动到该点
      if (target !== undefined && HOSTILE_TYPES.has(target.typeName)) {
        commandAttack(entityId, append);
        return;
      }
      // 登车：目标带 carrier，且选中集里还有载具以外的实体（只选载具自己时仍按移动处理）。
      // 一个单位挂多个 carrier 时优先选还有空位的那个；全满则仍发第一个（引擎按满舱丢弃）。
      if (
        target !== undefined &&
        target.carriers !== null &&
        target.carriers.length > 0 &&
        selectedIds.value.some((id) => id !== entityId && entities.has(id))
      ) {
        const carrier =
          target.carriers.find((candidate) => {
            const max = Number(candidate.maxSize);
            const used = Number(candidate.usedSpace);
            return !Number.isFinite(max) || !Number.isFinite(used) || used < max;
          }) ?? target.carriers[0];
        if (carrier !== undefined) {
          commandBoard(carrier.id, entityId);
          return;
        }
      }
    }
    // 点到传送门（已放置的门 / 带传送门组件的单位）→ 选中实体走到门边并传送，不发移动
    const portalId = portalTargetAt(world.x, world.y);
    if (portalId !== null) {
      // 未配对的已放置门没有目的地：不发 ENTER_PORTAL（否则单位只会走到门边再 failed），
      // 直接提示需要第二扇门与它配对。
      const placed = portals.get(portalId);
      if (placed !== undefined && placed.destinationDimensionId === null) {
        showInfo(i18n.global.t("oc.game.command.portalUnpaired"));
        return;
      }
      commandEnterPortal(portalId, append);
      return;
    }
    commandMove(world.x, world.y, append);
  }

  function onDblClick(event: MouseEvent): void {
    if (event.button !== 0) return;
    if (selectedIds.value.length === 0) return;
    cancelPendingClear(); // 双击成立：保留选择，不执行单击的清空
    const world = worldOf(event.offsetX, event.offsetY);
    // 双击实体 / 建筑 = 命中 → 全选视野内己方同类型；双击传送门 = 保持单击的选中（不扩展）；
    // 双击空地 = ATTACK_MOVE
    const entityId = hitEntity(world.x, world.y);
    if (entityId !== null) {
      selectSameTypeOnScreen("entity", entityId);
      return;
    }
    if (hitPortal(world.x, world.y) !== null) return;
    const buildingId = hitBuilding(world.x, world.y);
    if (buildingId !== null) {
      selectSameTypeOnScreen("building", buildingId);
      return;
    }
    commandAttackMove(world.x, world.y, event.shiftKey);
  }

  function onWheel(event: WheelEvent): void {
    event.preventDefault();
    const { width, height } = view();
    camera.zoomAt(event.offsetX, event.offsetY, width, height, event.deltaY);
  }

  function onMouseLeave(): void {
    input.inside = false;
    mouseScreen.value = { x: input.mouseX, y: input.mouseY, inside: false };
    pressing = false;
    input.dragBox = null;
  }

  /** 库存条目拖放到画布：可投放（友好单位或带库存的建筑）时显示 move 光标 */
  function onDragOver(event: DragEvent): void {
    if (pendingTransfer.value === null) return;
    event.preventDefault();
    if (event.dataTransfer !== null) event.dataTransfer.dropEffect = "move";
  }

  /**
   * 库存条目拖放到画布 → TRANSFER。目标判定两级：命中友好实体（≠ 源）走实体路径
   * （详情镜像取库存）；实体未命中时兜底 hitBuilding —— 仓库等建筑是合法接收方
   * （≠ 源宿主），目标库存 id 取建筑行 inventories 的第一个槽位（契约未下发容量，
   * 满仓与否由服务端校验，拒绝时走命令错误 toast）；两级都落空 → miss 提示。
   */
  function onDrop(event: DragEvent): void {
    const pending = pendingTransfer.value;
    if (pending === null) return;
    event.preventDefault();
    const world = worldOf(event.offsetX, event.offsetY);
    // 实体路径：友好单位（≠ 源实体）→ 对方详情镜像的第一个库存槽位
    const entityId = hitEntity(world.x, world.y);
    if (entityId !== null) {
      const target = entities.get(entityId);
      if (
        target === undefined ||
        entityId === pending.sourceEntityId ||
        HOSTILE_TYPES.has(target.typeName)
      ) {
        showInfo(i18n.global.t("oc.game.panel.transferDropMiss"));
        return;
      }
      const targetInventoryId = firstInventoryId(entityId);
      if (targetInventoryId === null) {
        showInfo(i18n.global.t("oc.game.panel.transferNoTarget"));
        return;
      }
      commandTransfer(pending.sourceInventoryId, targetInventoryId, pending.itemName, pending.amount);
      pendingTransfer.value = null;
      return;
    }
    // 建筑兜底：拖到仓库等建筑上也能转进（库存槽位在 buildings 表条目上）
    const buildingId = hitBuilding(world.x, world.y);
    if (buildingId === null || buildingId === pending.sourceEntityId) {
      // 未命中任何接收方（空地/拖回自身宿主）→ miss 提示
      showInfo(i18n.global.t("oc.game.panel.transferDropMiss"));
      return;
    }
    const buildingSlot = buildings.get(buildingId)?.inventories?.[0];
    if (buildingSlot === undefined) {
      // 建筑没有可用库存槽位 → no-target 提示
      showInfo(i18n.global.t("oc.game.panel.transferNoTarget"));
      return;
    }
    commandTransfer(pending.sourceInventoryId, buildingSlot.id, pending.itemName, pending.amount);
    pendingTransfer.value = null;
  }

  /**
   * 键盘滚动采集（渲染循环消费）：方向键与 WASD 并存（两套键位都生效）；Control 单独
   * 入集合作加速标记（消费处判断，跟具体方向键组合无关）。preventDefault 挡掉浏览器
   * 对这些组合的默认行为（Ctrl+S/Ctrl+D 等；Ctrl+W 是浏览器保留组合，挡不住但尽力而为）。
   * 输入框/文本域聚焦时不采集，避免打字时视角乱跑；keyup 不做焦点判断，保证释放一定出集合。
   */
  function onKeyDown(event: KeyboardEvent): void {
    const target = event.target;
    if (target instanceof HTMLInputElement || target instanceof HTMLTextAreaElement) return;
    const key = normalizedKey(event);
    if (event.key.startsWith("Arrow") || PAN_KEYS.has(key) || key === "Control") {
      input.keys.add(key);
      event.preventDefault();
      return;
    }
    if (event.key === "Escape") {
      cancelPendingClear();
      if (buildPlacing.value !== null) {
        buildPlacing.value = null;
        return;
      }
      if (creativePlacing.value !== null) {
        creativePlacing.value = null;
        return;
      }
      clearSelection();
    }
  }

  function onKeyUp(event: KeyboardEvent): void {
    input.keys.delete(normalizedKey(event));
  }

  /** 窗口失焦清空按下集合：alt-tab 时页面收不到 keyup，按住的键会永远卡在集合里 */
  function onBlur(): void {
    input.keys.clear();
  }

  canvas.addEventListener("mousedown", onMouseDown);
  canvas.addEventListener("mousemove", onMouseMove);
  canvas.addEventListener("mouseup", onMouseUp);
  canvas.addEventListener("contextmenu", onContextMenu);
  canvas.addEventListener("dblclick", onDblClick);
  canvas.addEventListener("wheel", onWheel, { passive: false });
  canvas.addEventListener("mouseleave", onMouseLeave);
  canvas.addEventListener("dragover", onDragOver);
  canvas.addEventListener("drop", onDrop);
  window.addEventListener("keydown", onKeyDown);
  window.addEventListener("keyup", onKeyUp);
  window.addEventListener("blur", onBlur);

  input.detach = () => {
    canvas.removeEventListener("mousedown", onMouseDown);
    canvas.removeEventListener("mousemove", onMouseMove);
    canvas.removeEventListener("mouseup", onMouseUp);
    canvas.removeEventListener("contextmenu", onContextMenu);
    canvas.removeEventListener("dblclick", onDblClick);
    canvas.removeEventListener("wheel", onWheel);
    canvas.removeEventListener("mouseleave", onMouseLeave);
    canvas.removeEventListener("dragover", onDragOver);
    canvas.removeEventListener("drop", onDrop);
    window.removeEventListener("keydown", onKeyDown);
    window.removeEventListener("keyup", onKeyUp);
    window.removeEventListener("blur", onBlur);
  };

  return input;
}

/** 鼠标悬停的 tile 世界坐标（整瓦片，建造 ghost 对齐用） */
export function tileOf(worldX: number, worldY: number): { x: number; y: number } {
  return { x: Math.floor(worldX), y: Math.floor(worldY) };
}

/** 建造 ghost 的默认占地（footprint 提示缺席时） */
export const DEFAULT_FOOTPRINT = { width: 1, height: 1 };
