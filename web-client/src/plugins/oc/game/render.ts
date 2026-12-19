import type { Camera } from "./camera";
import type { GameInput } from "./input";
import { tileOf, DEFAULT_FOOTPRINT } from "./input";
import * as interp from "./interp";
import * as chunks from "./chunks";
import { updateTurrets, drawEntity, drawBuilding, drawSelectionRing } from "./sprites";
import {
  buildings,
  buildPlacing,
  currentDimensionId,
  entities,
  orderSnapshots,
  portals,
  selectedIds,
} from "./state";
import { waypointsOf } from "./orders";
import { capsOfType } from "./registry";
import { CHUNK_KEEP_RANGE, CHUNK_TILES, PAN_BOOST_FACTOR } from "./constants";
import { capsOf, entryOf } from "./registry";
import { loadTexture, resolveTextureUrl } from "./textures";

/**
 * 渲染循环（rAF 单循环）：每帧依次做相机平移（边缘滚动 + 方向键/WASD，Ctrl 加速）→
 * 插值推进 → 炮塔角推进 → 视野区块保障 + LRU → 绘制（地形离屏贴图 → 建筑层 →
 * 订单路径 → 实体层 + 选中圈 → 建造 ghost → 框选矩形）。UI 色（accent）从 canvas
 * 计算样式读。
 */

const PRUNE_INTERVAL_MS = 2000;

export class GameRenderer {
  private canvas: HTMLCanvasElement;
  private ctx: CanvasRenderingContext2D | null = null;
  private camera: Camera;
  private input: GameInput;
  private rafId = 0;
  private lastNow = 0;
  private lastPruneAt = 0;
  private width = 0;
  private height = 0;

  constructor(canvas: HTMLCanvasElement, camera: Camera, input: GameInput) {
    this.canvas = canvas;
    this.camera = camera;
    this.input = input;
    this.ctx = canvas.getContext("2d");
  }

  setSize(width: number, height: number): void {
    this.width = width;
    this.height = height;
  }

  start(): void {
    if (this.rafId !== 0) return;
    this.lastNow = performance.now();
    const step = (now: number): void => {
      this.rafId = window.requestAnimationFrame(step);
      this.frame(now);
    };
    this.rafId = window.requestAnimationFrame(step);
  }

  stop(): void {
    if (this.rafId === 0) return;
    window.cancelAnimationFrame(this.rafId);
    this.rafId = 0;
  }

  /** 主题 accent（canvas 读不到 CSS 变量） */
  private accent(): string {
    const value = getComputedStyle(this.canvas).getPropertyValue("--oc-accent").trim();
    return value !== "" ? value : "#6060ff";
  }

  private frame(now: number): void {
    const ctx = this.ctx;
    if (ctx === null) return;
    const dtSec = Math.min((now - this.lastNow) / 1000, 0.1);
    this.lastNow = now;
    const dimension = currentDimensionId.value;

    /* 相机平移：方向键/WASD（两套并存）+ 边缘滚动；Ctrl 按住时键盘分量加速（贴边滚动维持常规速度） */
    let dx = 0;
    let dy = 0;
    if (this.input.keys.has("ArrowLeft") || this.input.keys.has("a")) dx -= 1;
    if (this.input.keys.has("ArrowRight") || this.input.keys.has("d")) dx += 1;
    if (this.input.keys.has("ArrowUp") || this.input.keys.has("w")) dy -= 1;
    if (this.input.keys.has("ArrowDown") || this.input.keys.has("s")) dy += 1;
    const boost = this.input.keys.has("Control") ? PAN_BOOST_FACTOR : 1;
    const edge = this.camera.edgeScroll(
      this.input.mouseX,
      this.input.mouseY,
      this.width,
      this.height,
      this.input.inside,
    );
    this.camera.panByInput(dx * boost + edge.dx, dy * boost + edge.dy, dtSec);

    /* 插值 + 炮塔 */
    for (const entity of entities.values()) {
      if (entity.dimensionId === dimension) interp.tick(entity.id, now);
    }
    updateTurrets(dtSec);

    /* 视野区块保障 + 定期 LRU */
    const halfW = this.width / 2 / this.camera.tileSize;
    const halfH = this.height / 2 / this.camera.tileSize;
    const minCx = Math.floor((this.camera.cx - halfW) / CHUNK_TILES);
    const maxCx = Math.floor((this.camera.cx + halfW) / CHUNK_TILES);
    const minCy = Math.floor((this.camera.cy - halfH) / CHUNK_TILES);
    const maxCy = Math.floor((this.camera.cy + halfH) / CHUNK_TILES);
    chunks.ensureArea(dimension, minCx, maxCx, minCy, maxCy, now);
    if (now - this.lastPruneAt > PRUNE_INTERVAL_MS) {
      this.lastPruneAt = now;
      chunks.prune(dimension, minCx - CHUNK_KEEP_RANGE, maxCx + CHUNK_KEEP_RANGE, minCy - CHUNK_KEEP_RANGE, maxCy + CHUNK_KEEP_RANGE);
    }

    /* 绘制 */
    ctx.imageSmoothingEnabled = false;
    ctx.fillStyle = "#141414";
    ctx.fillRect(0, 0, this.width, this.height);
    this.drawTerrain(ctx);
    this.drawPortals(ctx);
    this.drawBuildings(ctx);
    this.drawOrderPaths(ctx);
    this.drawBuildBeams(ctx, now);
    this.drawEntities(ctx, now);
    this.drawGhost(ctx);
    this.drawDragBox(ctx);
  }

  /** 地形层：区块离屏画布放大贴图（64×64 → tileSize×tileSize/瓦片） */
  private drawTerrain(ctx: CanvasRenderingContext2D): void {
    const dimension = currentDimensionId.value;
    const ts = this.camera.tileSize;
    const halfW = this.width / 2 / ts;
    const halfH = this.height / 2 / ts;
    const minCx = Math.floor((this.camera.cx - halfW) / CHUNK_TILES);
    const maxCx = Math.floor((this.camera.cx + halfW) / CHUNK_TILES);
    const minCy = Math.floor((this.camera.cy - halfH) / CHUNK_TILES);
    const maxCy = Math.floor((this.camera.cy + halfH) / CHUNK_TILES);
    for (let cy = minCy; cy <= maxCy; cy++) {
      for (let cx = minCx; cx <= maxCx; cx++) {
      const entry = chunks.readyChunk(dimension, cx, cy);
      if (entry === null || entry.canvas === null) continue;
      // 相邻区块共用同一组整数边缘坐标（本块右/下边缘与邻块左/上边缘是同一表达式取整，
      // 数值必然相等）：浮点目标矩形会在接缝处被亚像素混色出偶发暗缝（地图像被割裂）
      const left = Math.round(this.camera.worldToScreenX(cx * CHUNK_TILES, this.width));
      const top = Math.round(this.camera.worldToScreenY(cy * CHUNK_TILES, this.height));
      const right = Math.round(this.camera.worldToScreenX((cx + 1) * CHUNK_TILES, this.width));
      const bottom = Math.round(this.camera.worldToScreenY((cy + 1) * CHUNK_TILES, this.height));
      ctx.drawImage(entry.canvas, left, top, right - left, bottom - top);
      }
    }
  }

  // 传送门地面标记：双层圆环（accent 外圈 + 白色内圈），进入交互在选中面板
  private drawPortals(ctx: CanvasRenderingContext2D): void {
    const dimension = currentDimensionId.value;
    const ts = this.camera.tileSize;
    for (const portal of portals.values()) {
      if (portal.dimensionId !== dimension) continue;
      const sx = this.camera.worldToScreenX(portal.x + 0.5, this.width);
      const sy = this.camera.worldToScreenY(portal.y + 0.5, this.height);
      if (sx < -64 || sy < -64 || sx > this.width + 64 || sy > this.height + 64) continue;
      // 注册表下发了贴图且已加载 → 画贴图（门占地 2×2，锚点是左上角）；否则退回圆环标记
      const entry = entryOf(portal.typeName);
      const textureUrl = entry === null ? undefined : capsOf(entry).textureUrl;
      const texture = textureUrl === undefined ? null : loadTexture(resolveTextureUrl(textureUrl));
      if (texture !== null && texture.complete && texture.naturalWidth > 0) {
        ctx.drawImage(texture, sx - ts, sy - ts, ts * 2, ts * 2);
        continue;
      }
      const r = ts * 0.6;
      ctx.beginPath();
      ctx.arc(sx, sy, r, 0, Math.PI * 2);
      ctx.strokeStyle = this.accent();
      ctx.lineWidth = Math.max(1.5, ts * 0.08);
      ctx.stroke();
      ctx.beginPath();
      ctx.arc(sx, sy, r * 0.55, 0, Math.PI * 2);
      ctx.strokeStyle = "rgba(255, 255, 255, 0.55)";
      ctx.lineWidth = Math.max(1, ts * 0.05);
      ctx.stroke();
    }
  }

  private drawBuildings(ctx: CanvasRenderingContext2D): void {
    const dimension = currentDimensionId.value;
    const ts = this.camera.tileSize;
    const accent = this.accent();
    for (const building of buildings.values()) {
      if (building.dimensionId !== dimension) continue;
      const sx = this.camera.worldToScreenX(building.x, this.width);
      const sy = this.camera.worldToScreenY(building.y, this.height);
      const visible =
        sx + building.width * ts >= 0 &&
        sy + building.height * ts >= 0 &&
        sx <= this.width &&
        sy <= this.height;
      if (!visible) continue;
      // 施工中的建筑（isBuilding 幽灵楼）半透明绘制：可辨识的脚手架观感，
      // 完工转正后恢复正常不透明
      const ghost = (building as { isBuilding?: boolean }).isBuilding === true;
      if (ghost) ctx.globalAlpha = 0.5;
      drawBuilding(
        ctx,
        building,
        sx,
        sy,
        ts,
        selectedIds.value.includes(building.id) ? accent : null,
      );
      if (ghost) ctx.globalAlpha = 1;
    }
  }

  /** 选中实体的订单路径虚线（move/attack-move 的 waypoints） */
  private drawOrderPaths(ctx: CanvasRenderingContext2D): void {
    const accent = this.accent();
    ctx.setLineDash([6, 4]);
    ctx.lineWidth = 1.5;
    for (const id of selectedIds.value) {
      const entity = entities.get(id);
      if (entity === undefined) continue;
      const display = interp.displayOf(id) ?? { x: entity.x, y: entity.y };
      const waypoints = waypointsOf(orderSnapshots.get(id));
      if (waypoints.length === 0) continue;
      ctx.strokeStyle = accent;
      ctx.beginPath();
      ctx.moveTo(this.camera.worldToScreenX(display.x, this.width), this.camera.worldToScreenY(display.y, this.height));
      for (const waypoint of waypoints) {
        ctx.lineTo(this.camera.worldToScreenX(waypoint.x, this.width), this.camera.worldToScreenY(waypoint.y, this.height));
      }
      ctx.stroke();
    }
    ctx.setLineDash([]);
  }

  /**
   * 建造光束（铁锈战争式）：建造者 → 施工点脚印中心的绿色双层光束（外辉光 + 内芯），
   * 亮度随时间缓慢脉动；施工点再叠一圈脉冲光环。数据源是订单快照的 build 类型当前
   * 订单（destinationX/Y = 服务端下发的脚印中心），订单完成/失败后帧停更、快照清空，
   * 光束自然消失——不需要客户端维护任何建造状态。
   */
  private drawBuildBeams(ctx: CanvasRenderingContext2D, now: number): void {
    const pulse = 0.75 + 0.25 * Math.sin(now / 240);
    for (const [hostId, snapshot] of orderSnapshots) {
      const current = snapshot.current;
      if (current === null || current.type !== "build" || snapshot.state !== "running") continue;
      if (current.destinationX === undefined || current.destinationY === undefined) continue;
      const builder = entities.get(hostId);
      if (builder === undefined || builder.dimensionId !== currentDimensionId.value) continue;
      const from = interp.displayOf(hostId) ?? { x: builder.x, y: builder.y };
      const fx = this.camera.worldToScreenX(from.x, this.width);
      const fy = this.camera.worldToScreenY(from.y, this.height);
      const tx = this.camera.worldToScreenX(current.destinationX, this.width);
      const ty = this.camera.worldToScreenY(current.destinationY, this.height);
      ctx.beginPath();
      ctx.moveTo(fx, fy);
      ctx.lineTo(tx, ty);
      ctx.strokeStyle = `rgba(90, 230, 90, ${0.22 * pulse})`;
      ctx.lineWidth = Math.max(5, this.camera.tileSize * 0.22);
      ctx.stroke();
      ctx.strokeStyle = `rgba(150, 255, 150, ${0.85 * pulse})`;
      ctx.lineWidth = Math.max(1.5, this.camera.tileSize * 0.07);
      ctx.stroke();
      ctx.beginPath();
      ctx.arc(tx, ty, Math.max(3, this.camera.tileSize * 0.18 * pulse), 0, Math.PI * 2);
      ctx.strokeStyle = `rgba(150, 255, 150, ${0.6 * pulse})`;
      ctx.lineWidth = 1.5;
      ctx.stroke();
    }
  }

  private drawEntities(ctx: CanvasRenderingContext2D, now: number): void {
    const dimension = currentDimensionId.value;
    const ts = this.camera.tileSize;
    const accent = this.accent();
    for (const entity of entities.values()) {
      if (entity.dimensionId !== dimension) continue;
      const display = interp.displayOf(entity.id) ?? { x: entity.x, y: entity.y };
      const sx = this.camera.worldToScreenX(display.x, this.width);
      const sy = this.camera.worldToScreenY(display.y, this.height);
      const cull = Math.max(entity.radius * ts, ts) * 2;
      if (sx < -cull || sx > this.width + cull || sy < -cull || sy > this.height + cull) continue;
      drawEntity(ctx, entity, sx, sy, ts, now);
      if (selectedIds.value.includes(entity.id)) {
        drawSelectionRing(ctx, sx, sy, entity.radius * ts * 1.15, accent);
      }
    }
  }

  /** 建造放置模式 ghost（footprint 提示缺席按 1×1） */
  private drawGhost(ctx: CanvasRenderingContext2D): void {
    const recipe = buildPlacing.value;
    if (recipe === null || !this.input.inside) return;
    const world = {
      x: this.camera.screenToWorldX(this.input.mouseX, this.width),
      y: this.camera.screenToWorldY(this.input.mouseY, this.height),
    };
    const tile = tileOf(world.x, world.y);
    const footprint = capsOfType(recipe).footprint ?? DEFAULT_FOOTPRINT;
    const sx = this.camera.worldToScreenX(tile.x, this.width);
    const sy = this.camera.worldToScreenY(tile.y, this.height);
    ctx.strokeStyle = this.accent();
    ctx.setLineDash([4, 3]);
    ctx.lineWidth = 2;
    ctx.strokeRect(sx, sy, footprint.width * this.camera.tileSize, footprint.height * this.camera.tileSize);
    ctx.setLineDash([]);
  }

  /** 左键拖拽框选矩形 */
  private drawDragBox(ctx: CanvasRenderingContext2D): void {
    const box = this.input.dragBox;
    if (box === null) return;
    ctx.strokeStyle = this.accent();
    ctx.fillStyle = "rgba(96, 96, 255, 0.12)";
    ctx.lineWidth = 1;
    const x = Math.min(box.x0, box.x1);
    const y = Math.min(box.y0, box.y1);
    const w = Math.abs(box.x1 - box.x0);
    const h = Math.abs(box.y1 - box.y0);
    ctx.fillRect(x, y, w, h);
    ctx.strokeRect(x + 0.5, y + 0.5, w, h);
  }
}
