import type { Camera } from "./camera";
import { readyKeys } from "./chunks";
import { entities, buildings, currentDimensionId } from "./state";
import { COMBAT_TYPES, ENGINEER_TYPES, HOSTILE_TYPES } from "./constants";

/**
 * 右上角雷达图：以当前相机为中心的小地图（160×160）。
 * - 已加载 chunk 网格：淡色方块；
 * - 实体点：己方/普通 = --oc-accent，敌对 = 红，战斗/工程类型再做色相微调；
 * - 建筑点：稍大暗块；视野矩形框：白描边。
 * 覆盖半径自适应 = max(视野宽高) × 1.2 瓦片。颜色经参数注入（canvas 里读不到 CSS 变量）。
 */

export function drawRadar(
  ctx: CanvasRenderingContext2D,
  size: number,
  camera: Camera,
  viewWidth: number,
  viewHeight: number,
  accent: string,
): void {
  ctx.clearRect(0, 0, size, size);
  ctx.fillStyle = "rgba(10, 10, 12, 0.85)";
  ctx.fillRect(0, 0, size, size);

  const rangeTiles = Math.max(viewWidth, viewHeight) * 1.2;
  const pxPerTile = size / (rangeTiles * 2);
  const centerX = size / 2;
  const centerY = size / 2;
  const toX = (worldX: number): number => centerX + (worldX - camera.cx) * pxPerTile;
  const toY = (worldY: number): number => centerY + (worldY - camera.cy) * pxPerTile;

  // 已加载区块：淡色描边方块
  ctx.strokeStyle = "rgba(224, 224, 224, 0.16)";
  ctx.lineWidth = 1;
  const chunkPx = 64 * pxPerTile;
  for (const { cx, cy } of readyKeys(currentDimensionId.value)) {
    ctx.strokeRect(toX(cx * 64), toY(cy * 64), chunkPx, chunkPx);
  }

  const dimension = currentDimensionId.value;
  // 建筑点（暗块）
  ctx.fillStyle = "rgba(200, 190, 150, 0.7)";
  for (const building of buildings.values()) {
    if (building.dimensionId !== dimension) continue;
    const w = Math.max(2, building.width * pxPerTile);
    const h = Math.max(2, building.height * pxPerTile);
    ctx.fillRect(toX(building.x), toY(building.y), w, h);
  }

  // 实体点（类型微调色 + 敌对红）
  for (const entity of entities.values()) {
    if (entity.dimensionId !== dimension) continue;
    ctx.fillStyle = dotColor(entity.typeName, accent);
    ctx.beginPath();
    ctx.arc(toX(entity.x), toY(entity.y), 2, 0, Math.PI * 2);
    ctx.fill();
  }

  // 视野矩形框
  ctx.strokeStyle = "rgba(255, 255, 255, 0.8)";
  ctx.lineWidth = 1;
  ctx.strokeRect(
    toX(camera.cx - viewWidth / 2),
    toY(camera.cy - viewHeight / 2),
    viewWidth * pxPerTile,
    viewHeight * pxPerTile,
  );
}

function dotColor(typeName: string, accent: string): string {
  if (HOSTILE_TYPES.has(typeName)) return "#e05050";
  if (COMBAT_TYPES.has(typeName)) return "#8ab4ff";
  if (ENGINEER_TYPES.has(typeName)) return accent;
  return "#c8c8d0";
}
