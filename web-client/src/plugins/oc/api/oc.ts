import type { Query } from "./client";
import { requestJson } from "./client";
import { endpoints } from "./endpoints";
import type {
  OcBootstrap,
  OcChunkView,
  OcCommand,
  OcCommandPayload,
  OcEntity,
  OcInstruction,
  OcPlayer,
} from "./types";

/** oc-server REST 封装：公共读开放，private 依赖 client.ts 自动注入的 Bearer */

/** 世界引导：world + 全部维度（公开端点，无需登录） */
export function getBootstrap(): Promise<OcBootstrap> {
  return requestJson<OcBootstrap>(endpoints.worldBootstrap);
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

/** 单区块的实体列表（不含子弹） */
export function getEntities(
  dimensionId: number,
  x: number,
  y: number,
): Promise<OcEntity[]> {
  const query: Query = { dimensionId, x, y };
  return requestJson<OcEntity[]>(endpoints.entities, { query });
}

/** 玩家档案：首次调用触发服务端给本账号生成 avatar 实体 */
export function getPlayer(): Promise<OcPlayer> {
  return requestJson<OcPlayer>(endpoints.player);
}

/** 本账号的常驻物流指令列表 */
export function getInstructions(): Promise<OcInstruction[]> {
  return requestJson<OcInstruction[]>(endpoints.instructions);
}

/** 提交玩家命令：表单字段直传（键=@RequestParam 名），成功回显落库命令 */
export async function sendCommand(
  type: string,
  payload: OcCommandPayload,
): Promise<OcCommand> {
  return requestJson<OcCommand>(endpoints.command, {
    method: "POST",
    body: { type, ...payload },
  });
}
