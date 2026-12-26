import { ref, watch } from "vue";
import {
  getCreativeStatus,
  postCreativeBuild,
  postCreativeKill,
  postCreativeSpawn,
} from "../api/oc";
import { ApiError } from "../api/client";
import type { OcCreativeStatus } from "../api/types";
import { showError } from "../errors";
import { buildPlacing, currentDimensionId, playerId, removeSelected, uiVersion } from "./state";

/**
 * 创造模式（客户端侧状态 + 动作封装）。模式开关不在客户端：状态只取决于该玩家的化身是否
 * 为创造玩家体（由管理员在数据侧设置，重新进世界生效），客户端只经
 * GET /private/oc/creative 只读拉取——进世界/切维度时强制一次，此后跟随轮询慢节流
 * （5s 下限 + 在途去重，失败静默）；读到 enabled 后按 entityId 重新锚定「我的化身」
 * （他在别处被换体也能自愈，同位置换体相机不动）。
 * - 放置模式 creativePlacing 与既有 buildPlacing 互斥（进一个清另一个）；左键在画布消费
 *   （建筑即时落成 / 单位落点生成，成功后保持模式可连续放置），Esc / 右键取消；
 * - kill：创造模式下右键目标点 = 即时移除该点的实体/建筑体（404 = 目标刚消失，静默）；
 *   非创造模式右键行为完全不变。
 */

/** 创造模式只读开关（化身是否为创造玩家体 oc.engine.entity.creative-player） */
export const creativeEnabled = ref(false);

/** 创造体实体 id（enabled 才有值；与 playerId 冗余保存，锚定逻辑用它做差值判断） */
export const creativeEntityId = ref<number | null>(null);

/** 创造放置模式：building = 即时落成的建筑；unit = 落点生成 count 个单位 */
export interface CreativePlacing {
  kind: "building" | "unit";
  name: string;
  count: number;
}
export const creativePlacing = ref<CreativePlacing | null>(null);

/** 生成列表排除的玩家化身类型（玩家/创造玩家体都不进「训练单位」列表） */
export const CREATIVE_SPAWN_EXCLUDED: ReadonlySet<string> = new Set([
  "oc.engine.entity.player",
  "oc.engine.entity.creative-player",
]);

/* ---------- 状态拉取 / 锚定 ---------- */

let refreshInFlight = false;
let lastRefreshAt = 0;
/** 只读状态的最小刷新间隔（毫秒）：跟随轮询的节流下限，进世界/切维度的强制刷新不受限 */
const REFRESH_MIN_INTERVAL_MS = 5000;

/**
 * 拉一次创造模式状态（force = 进世界/切维度等时点不受节流限制；失败静默：旧服务端无该
 * 端点 / 网络抖动，下一轮再试）
 */
export async function refreshCreativeStatus(force = false): Promise<void> {
  const now = performance.now();
  if (!force && now - lastRefreshAt < REFRESH_MIN_INTERVAL_MS) return;
  if (refreshInFlight) return;
  refreshInFlight = true;
  lastRefreshAt = now;
  try {
    applyStatus(await getCreativeStatus());
  } catch {
    /* 静默：端点未上线（404）或网络失败，下一轮再试 */
  } finally {
    refreshInFlight = false;
  }
}

/** 状态入表：enabled 才认 entityId（未开启时响应 entityId 为 null，不动 playerId） */
function applyStatus(status: OcCreativeStatus): void {
  creativeEnabled.value = status.enabled;
  creativeEntityId.value = status.enabled ? status.entityId : null;
  if (!status.enabled) {
    // 模式被数据侧关掉：放置 ghost 随之失效，一并清掉
    creativePlacing.value = null;
    return;
  }
  if (status.entityId !== null && status.entityId !== playerId.value) {
    // 进世界发现化身是创造玩家体 / 他在别处被换体：把「我的化身」锚到 entityId，
    // 旧 id 的选中随之清除；同位置换体，相机不动（不置 pendingCenter）
    reanchorAvatar(status.entityId);
  }
}

/** 化身重锚：playerId 指向 GET 下发的实体 id + 清掉旧 id 的选中（若在选中集）+ bump 面板 */
function reanchorAvatar(entityId: number): void {
  const previous = playerId.value;
  playerId.value = entityId;
  if (previous !== null) removeSelected(previous);
  uiVersion.value++;
}

/* ---------- 放置模式（与 buildPlacing 互斥） ---------- */

// 普通建造放置进入时清掉创造放置（互斥：两套 ghost 不叠画）
watch(buildPlacing, (value) => {
  if (value !== null) creativePlacing.value = null;
});

/** 进入创造放置模式（面板「放置/生成」按钮触发；面板随后自行关闭让出画面） */
export function enterCreativePlacing(kind: CreativePlacing["kind"], name: string, count: number): void {
  buildPlacing.value = null;
  creativePlacing.value = { kind, name, count };
}

/** 画布左键消费放置模式：建筑即时落成 / 单位落点生成；成功不清模式（可连续放置） */
export function placeCreativeAt(tileX: number, tileY: number): void {
  const placing = creativePlacing.value;
  if (placing === null) return;
  if (placing.kind === "building") {
    postCreativeBuild(placing.name, currentDimensionId.value, tileX, tileY)
      .then(() => {
        /* 成功静默：新建筑行随区块轮询/WS 帧入表 */
      })
      .catch((error) => showError(error)); // 400 = 点位被挡/未加载/模式未开启等服务器原因，透出
    return;
  }
  postCreativeSpawn(placing.name, currentDimensionId.value, tileX, tileY, placing.count).catch(
    (error) => showError(error),
  );
}

/* ---------- 即时移除（右键目标点） ---------- */

/** 创造模式右键：移除该世界点的实体/建筑体（目标消失的 404 静默，其余错误透出） */
export function creativeKillAt(worldX: number, worldY: number): void {
  postCreativeKill(currentDimensionId.value, Math.floor(worldX), Math.floor(worldY)).catch(
    (error) => {
      if (error instanceof ApiError && error.status === 404) return; // 目标刚巧消失：竞态，静默
      showError(error);
    },
  );
}

/* ---------- 登出清理 ---------- */

export function resetLocal(): void {
  creativeEnabled.value = false;
  creativeEntityId.value = null;
  creativePlacing.value = null;
}
