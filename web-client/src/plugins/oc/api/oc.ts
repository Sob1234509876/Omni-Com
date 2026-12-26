import type { Query } from "./client";
import { requestJson } from "./client";
import { endpoints } from "./endpoints";
import type {
  OcBootstrap,
  OcChunkView,
  OcCommand,
  OcCommandPayload,
  OcCreativeBuildResult,
  OcCreativeGiveResult,
  OcCreativeKillResult,
  OcCreativeSpawnResult,
  OcCreativeStatus,
  OcEntity,
  OcInstruction,
  OcOrderSnapshot,
  OcPlayer,
  OcPlayerEntity,
  OcRegistryKind,
  OcRegistryEntry,
  OcServerTime,
} from "./types";

/** oc-server REST 封装：公共读开放，private 依赖 client.ts 自动注入的 Bearer */

/** 世界引导：world + 全部维度 + 引擎/地图名（公开端点，无需登录） */
export function getBootstrap(): Promise<OcBootstrap> {
  return requestJson<OcBootstrap>(endpoints.worldBootstrap);
}

/** 服务器时间戳（测 RTT + 客户端时钟对齐） */
export function getPing(): Promise<OcServerTime> {
  return requestJson<OcServerTime>(endpoints.ping);
}

/**
 * 内容注册表读取：按 kind 拉条目列表。lang 可选（缺席服务端按 zh-CN 解析），
 * 条目的 displayName/description 为该语言下的服务端解析文本（键回退）。
 */
export function getRegistry(kind: OcRegistryKind, lang?: string): Promise<OcRegistryEntry[]> {
  const query: Query = lang === undefined ? { kind } : { kind, lang };
  return requestJson<OcRegistryEntry[]>(endpoints.registry, { query });
}

/** 服务端语言包合并投影：GET /public/oc/i18n?lang= → 键值 map（查无该语言包 404） */
export function getI18n(lang: string): Promise<Record<string, string>> {
  const query: Query = { lang };
  return requestJson<Record<string, string>>(endpoints.i18n, { query });
}

/** 单区块视图（x/y 是区块坐标，瓦片坐标 = 区块 × 64） */
export function getChunk(
  dimensionId: number,
  x: number,
  y: number,
): Promise<OcChunkView> {
  const query: Query = { dimensionId, x, y };
  return requestJson<OcChunkView>(endpoints.chunk, { query });
}

/** 所在区块的实体列表（不含子弹；x/y 是世界瓦片坐标，服务端换算到包含它的区块） */
export function getEntities(
  dimensionId: number,
  x: number,
  y: number,
): Promise<OcEntity[]> {
  const query: Query = { dimensionId, x, y };
  return requestJson<OcEntity[]>(endpoints.entities, { query });
}

/** 单实体完整投影（含详情四槽位；404 = 实体未存活） */
export function getEntity(id: number): Promise<OcEntity> {
  const query: Query = { id };
  return requestJson<OcEntity>(endpoints.entity, { query });
}

/**
 * 批量实体投影（entity-changed ID 通道的拉取侧）：ids 逗号分隔，最多 256 个；行形状同
 * getEntity（含绝对位置 x/y/rotation/turretRotation 与详情四槽位，建筑行带 width/height），
 * 顺序同请求。未存活的 id 直接不在数组里（不整体 404）。
 */
export function getEntitiesByIds(ids: number[]): Promise<OcEntity[]> {
  const query: Query = { ids: ids.join(",") };
  return requestJson<OcEntity[]>(endpoints.entity, { query });
}

/** 玩家档案：首次调用触发服务端给本账号生成 avatar 实体 */
export function getPlayer(): Promise<OcPlayer> {
  return requestJson<OcPlayer>(endpoints.player);
}

/** 玩家 avatar 实体的当前位置与维度（定位按钮用；404 = 实体尚未生成） */
export function getPlayerEntity(): Promise<OcPlayerEntity> {
  return requestJson<OcPlayerEntity>(endpoints.playerEntity);
}

/** 本账号的常驻物流指令列表 */
export function getInstructions(): Promise<OcInstruction[]> {
  return requestJson<OcInstruction[]>(endpoints.instructions);
}

/** 提交玩家命令：JSON body（camelCase 槽位直绑 OcApiCommand），成功回显落库命令 */
export async function sendCommand(
  type: string,
  payload: OcCommandPayload,
): Promise<OcCommand> {
  return requestJson<OcCommand>(endpoints.command, {
    method: "POST",
    json: { type, ...payload },
  });
}

/**
 * 订单队列快照（current + progress + pending 摘要，客户端排订单 UI 用）：不带 componentId 是
 * 宿主实体自身的混合队列；带上是该工厂/建造臂组件的队列（宿主可为实体或建筑）
 */
export function getOrders(entityId: number, componentId?: number): Promise<OcOrderSnapshot> {
  const query: Query = componentId === undefined ? { entityId } : { entityId, componentId };
  return requestJson<OcOrderSnapshot>(endpoints.orders, { query });
}

/* ---------- 创造模式（化身是创造玩家体时开放；开关在服务端数据侧，客户端只读状态） ---------- */

/** 创造模式状态查询（enabled = 化身是创造玩家体；进世界/切维度 + 慢节流刷新，廉价只读） */
export function getCreativeStatus(): Promise<OcCreativeStatus> {
  return requestJson<OcCreativeStatus>(endpoints.creative);
}

/** 免材料获得物品到化身第一个库存（amount = natural 字符串；响应 amount = 最终总量） */
export function postCreativeGive(itemName: string, amount: string): Promise<OcCreativeGiveResult> {
  return requestJson<OcCreativeGiveResult>(endpoints.creativeGive, {
    method: "POST",
    json: { itemName, amount },
  });
}

/** 即时建造：无材料、无建造时间，x/y = footprint 左上角瓦片整数坐标；点位被挡/未加载 400 */
export function postCreativeBuild(
  buildingName: string,
  dimensionId: number,
  x: number,
  y: number,
): Promise<OcCreativeBuildResult> {
  return requestJson<OcCreativeBuildResult>(endpoints.creativeBuild, {
    method: "POST",
    json: { buildingName, dimensionId, x, y },
  });
}

/** 落点生成单位（count 缺省 1；响应 entityIds 与生成数量等长） */
export function postCreativeSpawn(
  entityName: string,
  dimensionId: number,
  x: number,
  y: number,
  count?: number,
): Promise<OcCreativeSpawnResult> {
  return requestJson<OcCreativeSpawnResult>(endpoints.creativeSpawn, {
    method: "POST",
    json: count === undefined ? { entityName, dimensionId, x, y } : { entityName, dimensionId, x, y, count },
  });
}

/** 即时移除该世界点的实体/建筑体（玩家化身被拒绝；404 = 那里什么都没有） */
export function postCreativeKill(
  dimensionId: number,
  x: number,
  y: number,
): Promise<OcCreativeKillResult> {
  return requestJson<OcCreativeKillResult>(endpoints.creativeKill, {
    method: "POST",
    json: { dimensionId, x, y },
  });
}
