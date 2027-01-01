import type { Camera } from "./camera";
import { readyChunk, readyKeys, refreshPendingMapColors } from "./chunks";
import { CHUNK_TILES, RADAR_RADIUS_TILES, sideColorOf } from "./constants";
import { rememberedTile } from "./mapTiles";
import { entities, buildings, currentDimensionId, portals, selfOwnerId } from "./state";
import { waypointsInDimension } from "./waypoints";

/**
 * 雷达图（右上角 160×160 小图）与旅行地图（J 键大地图）共用的绘制逻辑：以某中心点为
 * 准按固定世界半径铺一块「小地图」。
 * - 地块颜色：每个已加载 chunk 一张 64×64 离屏 canvas（1px = 1 瓦片，颜色 = 材质平均色
 *   或 renders/palette 色），逐区块一次 drawImage 缩放贴上，不逐像素取色；之后罩一层
 *   半透明黑（terrainDim）压暗，让实体点、路标点、视野框在地块色上仍然清楚；
 * - 已加载 chunk 网格：淡色描边方块；
 * - 实体点与建筑点：按与玩家的关系着色（#12）——我方绿、友方黄、中立方灰、敌对方红
 *   （关系判定见 constants.sideOf；小地图点不区分单位类型）；
 * - 传送门点：--oc-accent；路标点：路标色圆点 + 白描边（大地图另画名称标签）；
 * - 视野矩形框：白描边（主视口按 camera.tileSize 换算成瓦片）。
 * 小雷达以相机为中心、半径固定 RADAR_RADIUS_TILES；旅行地图经 options 换中心与半径
 * （滚轮缩放/拖拽平移）。颜色经参数注入（canvas 里读不到 CSS 变量）。
 */

/** drawRadar / radarToWorld 的覆盖选项（都缺席 = 小雷达默认：相机中心 + 雷达半径） */
export interface RadarViewOptions {
  /** 覆盖中心（世界瓦片坐标）；缺省 = 相机中心 */
  center?: { x: number; y: number };
  /** 覆盖半径（瓦片，中心 ±N）；缺省 = RADAR_RADIUS_TILES */
  radiusTiles?: number;
  /** 画路标名称标签（旅行地图开、小雷达关）；缺省 = 关 */
  waypointLabels?: boolean;
  /** 地块色上的压暗黑罩不透明度（0~1）；缺省 0.35（雷达更暗，旅行地图可调低） */
  terrainDim?: number;
}

/** 地图上每瓦片对应的像素数（覆盖半径固定 → 比例只随画布宽度与半径变） */
export function radarPxPerTile(width: number, radiusTiles: number = RADAR_RADIUS_TILES): number {
  return width / (radiusTiles * 2);
}

/**
 * 地图画布内某点 → 世界瓦片坐标（雷达点击跳视角 / 旅行地图右键建路标用）：drawRadar 的
 * toX/toY 反解，比例与绘制共用 radarPxPerTile。px/py 是画布 CSS 像素（相对画布左上角），
 * width/height 是画布 CSS 尺寸（中心点 = 画布几何中心）。
 */
export function radarToWorld(
  px: number,
  py: number,
  width: number,
  height: number,
  camera: Camera,
  options?: RadarViewOptions,
): { x: number; y: number } {
  const radius = options?.radiusTiles ?? RADAR_RADIUS_TILES;
  const center = options?.center ?? { x: camera.cx, y: camera.cy };
  const scale = radarPxPerTile(width, radius);
  return { x: center.x + (px - width / 2) / scale, y: center.y + (py - height / 2) / scale };
}

export function drawRadar(
  ctx: CanvasRenderingContext2D,
  width: number,
  height: number,
  camera: Camera,
  viewWidth: number,
  viewHeight: number,
  accent: string,
  options?: RadarViewOptions,
): void {
  const center = options?.center ?? { x: camera.cx, y: camera.cy };
  const radiusTiles = options?.radiusTiles ?? RADAR_RADIUS_TILES;
  const drawLabels = options?.waypointLabels === true;
  const terrainDim = options?.terrainDim ?? 0.35;

  ctx.clearRect(0, 0, width, height);
  ctx.fillStyle = "rgba(10, 10, 12, 0.85)";
  ctx.fillRect(0, 0, width, height);

  // 视野像素 → 瓦片（视野白框按 camera.tileSize 换算，大小随缩放联动）
  const viewTilesW = viewWidth / camera.tileSize;
  const viewTilesH = viewHeight / camera.tileSize;
  const pxPerTile = radarPxPerTile(width, radiusTiles);
  const centerX = width / 2;
  const centerY = height / 2;
  const toX = (worldX: number): number => centerX + (worldX - center.x) * pxPerTile;
  const toY = (worldY: number): number => centerY + (worldY - center.y) * pxPerTile;

  // 地块颜色：每区块一次 drawImage 缩放贴图（源 = 1px 1 瓦片的离屏 canvas；缩放走浏览器
  // 平滑平均，接近「该区域内多瓦片的平均色」观感），再罩半透明黑压暗
  const dimension = currentDimensionId.value;
  const chunkPx = CHUNK_TILES * pxPerTile;
  // 已探索地图记忆：把当前视野内已存过的地形小图先铺在底层（走过但当前没加载的区域也能
  // 看到）。实时 ready 区块随后覆盖在上面，所以地形/贴图变化仍以实时数据为准；正在加载
  // 或暂时缺失的区块也能被旧图先垫上，减少空洞。没有缓存到的块由 mapTiles 异步取，下一帧
  // 重画时出现。
  const rememberMinCx = Math.floor((center.x - radiusTiles) / CHUNK_TILES);
  const rememberMaxCx = Math.floor((center.x + radiusTiles) / CHUNK_TILES);
  const rememberMinCy = Math.floor((center.y - radiusTiles) / CHUNK_TILES);
  const rememberMaxCy = Math.floor((center.y + radiusTiles) / CHUNK_TILES);
  for (let cy = rememberMinCy; cy <= rememberMaxCy; cy++) {
    for (let cx = rememberMinCx; cx <= rememberMaxCx; cx++) {
      const image = rememberedTile(dimension, cx, cy);
      if (image !== null) {
        ctx.drawImage(image, toX(cx * CHUNK_TILES), toY(cy * CHUNK_TILES), chunkPx, chunkPx);
      }
    }
  }
  const chunksInView = readyKeys(dimension);
  for (const { cx, cy } of chunksInView) {
    const entry = readyChunk(dimension, cx, cy);
    if (entry === null || entry.canvas === null) continue;
    ctx.drawImage(entry.canvas, toX(cx * CHUNK_TILES), toY(cy * CHUNK_TILES), chunkPx, chunkPx);
  }
  ctx.fillStyle = `rgba(0, 0, 0, ${terrainDim})`;
  ctx.fillRect(0, 0, width, height);

  // 已加载区块：淡色描边方块
  ctx.strokeStyle = "rgba(224, 224, 224, 0.16)";
  ctx.lineWidth = 1;
  for (const { cx, cy } of chunksInView) {
    ctx.strokeRect(toX(cx * CHUNK_TILES), toY(cy * CHUNK_TILES), chunkPx, chunkPx);
  }

  // 建筑点：按与玩家的关系着色（我方绿 / 友方黄 / 中立方灰 / 敌对方红）
  const self = selfOwnerId();
  ctx.globalAlpha = 0.85;
  for (const building of buildings.values()) {
    if (building.dimensionId !== dimension) continue;
    const w = Math.max(2, building.width * pxPerTile);
    const h = Math.max(2, building.height * pxPerTile);
    ctx.fillStyle = sideColorOf(building, self);
    ctx.fillRect(toX(building.x), toY(building.y), w, h);
  }
  ctx.globalAlpha = 1;

  // 实体点：按与玩家的关系着色（我方绿 / 友方黄 / 中立方灰 / 敌对方红）
  for (const entity of entities.values()) {
    if (entity.dimensionId !== dimension) continue;
    ctx.fillStyle = sideColorOf(entity, self);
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

  // 路标点（当前维度；路标色圆点 + 白描边以便在深色地块上可见；旅行地图另画名称标签）
  const waypointRadius = drawLabels ? 4 : 2.5;
  ctx.textBaseline = "middle";
  for (const waypoint of waypointsInDimension(dimension)) {
    const px = toX(waypoint.x);
    const py = toY(waypoint.y);
    if (px < -12 || px > width + 12 || py < -12 || py > height + 12) continue;
    ctx.beginPath();
    ctx.arc(px, py, waypointRadius, 0, Math.PI * 2);
    ctx.fillStyle = waypoint.color;
    ctx.fill();
    ctx.lineWidth = 1.5;
    ctx.strokeStyle = "rgba(255, 255, 255, 0.9)";
    ctx.stroke();
    if (drawLabels) {
      // 名称标签：黑描边兜底 + 白字（点的颜色已经标在圆点上，文字保持高可读）
      ctx.font = "12px sans-serif";
      ctx.lineWidth = 3;
      ctx.strokeStyle = "rgba(0, 0, 0, 0.75)";
      ctx.strokeText(waypoint.name, px + waypointRadius + 3, py);
      ctx.fillStyle = "#ffffff";
      ctx.fillText(waypoint.name, px + waypointRadius + 3, py);
    }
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

  // 材质平均色的就绪探测：贴图晚于首画就绪时，这里（200ms 重画周期、内部限频 1s）
  // 顺带把已 ready 区块的离屏 canvas 重画换色，雷达与旅行地图随下一帧自动更新
  refreshPendingMapColors(performance.now());
}
