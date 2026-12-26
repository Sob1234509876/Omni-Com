import type { Camera } from "./camera";
import { readyKeys } from "./chunks";
import { entities, buildings, currentDimensionId, portals } from "./state";
import { COMBAT_TYPES, ENGINEER_TYPES, HOSTILE_TYPES, RADAR_RADIUS_TILES } from "./constants";

/**
 * 右上角雷达图：以当前相机为中心的小地图（160×160）。
 * - 已加载 chunk 网格：淡色方块；
 * - 实体点：己方/普通 = --oc-accent，敌对 = 红，战斗/工程类型再做色相微调；
 * - 建筑点：稍大暗块；视野矩形框：白描边。
 * 覆盖半径固定 = RADAR_RADIUS_TILES 瓦片（世界尺度恒定，白框大小随缩放联动）；调用方
 * 传入的视野宽高是画布 CSS 像素，经 camera.tileSize 换算成瓦片。颜色经参数注入
 * （canvas 里读不到 CSS 变量）。
 */

/** 雷达上每瓦片对应的像素数（雷达尺寸固定，覆盖半径固定 → 比例只随尺寸变） */
export function radarPxPerTile(size: number): number {
  return size / (RADAR_RADIUS_TILES * 2);
}

/**
 * 雷达画布内某点 → 世界瓦片坐标（点击跳转视角用）：drawRadar 的 toX/toY 的反解，
 * 比例与绘制共用 radarPxPerTile，点哪儿中心就落哪儿。px/py 是画布 CSS 像素（相对雷达左上角）。
 */
export function radarToWorld(
  px: number,
  py: number,
  size: number,
  camera: Camera,
): { x: number; y: number } {
  const scale = radarPxPerTile(size);
  return { x: camera.cx + (px - size / 2) / scale, y: camera.cy + (py - size / 2) / scale };
}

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

  // 视野像素 → 瓦片（此前直接把像素当瓦片用，白框/区块格比例错 12~72 倍且不随缩放变化）
  const viewTilesW = viewWidth / camera.tileSize;
  const viewTilesH = viewHeight / camera.tileSize;
  const pxPerTile = radarPxPerTile(size);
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

  // 传送门点（accent 描边点）
  for (const portal of portals.values()) {
    if (portal.dimensionId !== dimension) continue;
    ctx.fillStyle = accent;
    ctx.beginPath();
    ctx.arc(toX(portal.x + 0.5), toY(portal.y + 0.5), 2.5, 0, Math.PI * 2);
    ctx.fill();
  }

  // 视野矩形框：真实可视瓦片范围（位置随相机平移、大小随 zoom 缩放联动）
  ctx.strokeStyle = "rgba(255, 255, 255, 0.8)";
  ctx.lineWidth = 1;
  ctx.strokeRect(
    toX(camera.cx - viewTilesW / 2),
    toY(camera.cy - viewTilesH / 2),
    viewTilesW * pxPerTile,
    viewTilesH * pxPerTile,
  );
}

function dotColor(typeName: string, accent: string): string {
  if (HOSTILE_TYPES.has(typeName)) return "#e05050";
  if (COMBAT_TYPES.has(typeName)) return "#8ab4ff";
  if (ENGINEER_TYPES.has(typeName)) return accent;
  return "#c8c8d0";
}
