import type { Camera } from "./camera";
import type { GameInput } from "./input";
import type { OcCarrierDetail, OcPortalDetail } from "../api/types";
import { tileOf, DEFAULT_FOOTPRINT } from "./input";
import * as interp from "./interp";
import * as flow from "./flow";
import * as chunks from "./chunks";
import { stopFollow, updateFollow } from "./follow";
import { drawEntity, drawBuilding, drawSelectionRing, drawTurret } from "./sprites";
import {
  buildings,
  bullets,
  buildPlacing,
  currentDimensionId,
  entities,
  componentOrderSnapshots,
  orderSnapshots,
  portals,
  selfOwnerId,
  selectedIds,
} from "./state";
import { creativePlacing } from "./creative";
import { waypointsOf } from "./orders";
import {
  BASE_TILE_PX,
  CHUNK_KEEP_RANGE,
  CHUNK_TILES,
  HOSTILE_COLOR,
  PAN_BOOST_FACTOR,
  ATTACK_LINE_COLOR,
  ATTACK_LINE_WIDTH_PX,
  PORTAL_FLOW_COLOR,
  CAPACITY_BAR_COLOR,
  PORTAL_FOOTPRINT,
  sideColorOf,
  sideTintOf,
  turretVisible,
  TURRET_RANGE_LINE_ALPHA,
  TURRET_RANGE_LINE_WIDTH_PX,
} from "./constants";
import { capsOf, capsOfType, entryOf, turretRangeOf } from "./registry";
import { loadTexture, resolveTextureUrl } from "./textures";
import { i18n } from "../../../i18n";

/**
 * 渲染循环（rAF 单循环）：每帧依次做相机平移（边缘滚动 + 方向键/WASD，Ctrl 加速）→
 * 插值推进（位置 + 朝向）→ 视野区块保障 + LRU → 绘制（地形离屏贴图 → 建筑层 →
 * 订单路径 → 实体层 + 选中圈 → 炮塔射程圈 → 建造/创造 ghost → 框选矩形）。UI 色（accent）从 canvas
 * 计算样式读。
 */

const PRUNE_INTERVAL_MS = 2000;

/**
 * 传送门流量（能量）条：底黑 + 黄色填充，几何风格同血条/盾条。流量满（current >= maxFlow）
 * 或上限缺席/为 0、无显示值时**不画**并原位返回 top；未满时都画——空流量也画（只剩黑底 = 0%）。
 * current 是 flow.displayFlow 的滑动显示值（不是权威样本）。返回下一根条的 top（画了 =
 * 本条高度 + 间隙，多根纵向堆叠）。
 */
function drawFlowBar(
  ctx: CanvasRenderingContext2D,
  current: number | null,
  maxFlow: string | null | undefined,
  x: number,
  top: number,
  widthPx: number,
): number {
  const max = Number(maxFlow ?? NaN);
  if (current === null || !Number.isFinite(max) || max <= 0 || current >= max) return top;
  const h = Math.max(3, widthPx * 0.12);
  ctx.fillStyle = "#101010";
  ctx.fillRect(x, top, widthPx, h);
  ctx.fillStyle = PORTAL_FLOW_COLOR;
  ctx.fillRect(x, top, widthPx * Math.min(1, Math.max(0, current / max)), h);
  return top + h + 2;
}

/**
 * 载具载员容量条：底黑 + 青色填充，几何同血条/流量条。每个 carrier 一根，但只在载有乘员时画——
 * 空舱（没有乘客）不渲染，空卡车脚下保持干净；上限缺失/非法时跳过并原样返回 top。
 */
function drawCapacityBar(
  ctx: CanvasRenderingContext2D,
  usedSpace: string | null | undefined,
  maxSize: string | null | undefined,
  x: number,
  top: number,
  widthPx: number,
): number {
  const max = Number(maxSize ?? NaN);
  const used = Number(usedSpace ?? NaN);
  if (!Number.isFinite(max) || max <= 0 || !Number.isFinite(used)) return top;
  const h = Math.max(3, widthPx * 0.12);
  ctx.fillStyle = "#101010";
  ctx.fillRect(x, top, widthPx, h);
  ctx.fillStyle = CAPACITY_BAR_COLOR;
  ctx.fillRect(x, top, widthPx * Math.min(1, Math.max(0, used / max)), h);
  return top + h + 2;
}

/** "#rrggbb" → "rgba(r, g, b, a)"（阵营色加透明度用；解析不了回退 accent 的等价灰） */
function withAlpha(hex: string, alpha: number): string {
  const match = /^#([0-9a-f]{6})$/i.exec(hex.trim());
  if (match === null) return `rgba(96, 96, 255, ${alpha})`;
  const value = Number.parseInt(match[1] ?? "", 16);
  return `rgba(${(value >> 16) & 255}, ${(value >> 8) & 255}, ${value & 255}, ${alpha})`;
}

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
    const panX = dx * boost + edge.dx;
    const panY = dy * boost + edge.dy;
    // 跟随中只要手动平移（键盘/贴边滚动）就退出跟随，把视角控制权交还给玩家
    if (panX !== 0 || panY !== 0) stopFollow();
    this.camera.panByInput(panX, panY, dtSec);

    /* 插值（位置 + 车体/炮塔朝向） */
    for (const entity of entities.values()) {
      if (entity.dimensionId === dimension) interp.tick(entity.id, now);
    }
    // 带炮塔的建筑只有朝向要推进（位置不动）
    for (const building of buildings.values()) {
      if (building.dimensionId === dimension && building.turretRotation !== null) {
        interp.tick(building.id, now);
      }
    }

    /* 视角跟随：实体显示位置（已完成本帧插值）就是镜头中心；手动平移在上面已取消跟随 */
    updateFollow();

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
    this.drawPortals(ctx, now);
    this.drawBuildings(ctx, now);
    this.drawOrderPaths(ctx);
    this.drawAttackLines(ctx);
    this.drawBuildBeams(ctx, now);
    this.drawEntities(ctx, now);
    this.drawBullets(ctx, now);
    this.drawTurretRanges(ctx);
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
  private drawPortals(ctx: CanvasRenderingContext2D, now: number): void {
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
      const half = (PORTAL_FOOTPRINT / 2) * ts;
      if (texture !== null && texture.complete && texture.naturalWidth > 0) {
        ctx.drawImage(texture, sx - half, sy - half, half * 2, half * 2);
      } else {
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
      // 流量能量条贴在门占地底边下方（已放置的门是独立世界对象，没有宿主行：条画在门自己脚下）
      drawFlowBar(ctx, flow.displayFlow(portal.id, now), portal.maxFlow, sx - half, sy + half + 2, half * 2);
      // 选中描边：沿 2×2 足迹画一圈（门没有阵营行，用 accent）
      if (selectedIds.value.includes(portal.id) && !entities.has(portal.id) && !buildings.has(portal.id)) {
        ctx.strokeStyle = this.accent();
        ctx.lineWidth = 2;
        ctx.strokeRect(sx - half, sy - half, half * 2, half * 2);
      }
    }
  }

  private drawBuildings(ctx: CanvasRenderingContext2D, now: number): void {
    const dimension = currentDimensionId.value;
    const ts = this.camera.tileSize;
    const self = selfOwnerId();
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
      // #12 关系色：选中描边 = 关系色；非我方建筑默认渲染叠染关系色（我方保持原贴图）
      const selected = selectedIds.value.includes(building.id);
      const sideColor = sideColorOf(building, self);
      const tint = sideTintOf(building, self);
      // 施工中的建筑（isBuilding 幽灵楼）半透明绘制：可辨识的脚手架观感，
      // 完工转正后恢复正常不透明
      const ghost = building.isBuilding;
      if (ghost) ctx.globalAlpha = 0.5;
      drawBuilding(
        ctx,
        building,
        sx,
        sy,
        ts,
        selected ? sideColor : null,
        tint,
      );
      // #3 炮塔：带炮塔建筑（turret-post）在底座之上叠炮塔，朝向取 interp 的显示值
      // （最短弧插值 + 转速预测），中心 = footprint 中心，炮塔盒边长 = 短边 × 0.95
      const cx2 = sx + (building.width * ts) / 2;
      const cy2 = sy + (building.height * ts) / 2;
      if (building.turretRotation !== null && turretVisible(building.typeName)) {
        const turret = interp.turretOf(building.id) ?? building.turretRotation;
        drawTurret(
          ctx,
          cx2,
          cy2,
          turret,
          Math.min(building.width, building.height) * ts * 0.95,
          capsOfType(building.typeName).turretTextureUrl,
          tint,
        );
      }
      if (ghost) ctx.globalAlpha = 1;
      // #11 血条/盾条贴在占地底边下方；施工态（满血满盾的脚手架）不显示
      if (!ghost) {
        this.drawBars(
          ctx,
          sx,
          sy + building.height * ts + 2,
          building.width * ts,
          building.health,
          building.shield,
          building.maxHealth,
          building.maxShield,
          building.portals,
          null,
          now,
        );
      }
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
   * 进攻线段：选中、正在执行 attack 订单的实体 → 攻击目标（实体取插值显示位置，建筑取
   * 占地中心）一条实线，红色 × 中透明度；目标不在本地表（已死亡/尚未加载）不画。数据源是
   * 订单快照 current 的 targetId——订单结束（目标死亡/被取消）帧停更、快照清空，线自然消失。
   */
  private drawAttackLines(ctx: CanvasRenderingContext2D): void {
    const dimension = currentDimensionId.value;
    for (const id of selectedIds.value) {
      const entity = entities.get(id);
      if (entity === undefined || entity.dimensionId !== dimension) continue;
      const current = orderSnapshots.get(id)?.current;
      if (current === null || current === undefined || current.type !== "attack") continue;
      const targetId = current.targetId;
      if (targetId === undefined) continue;
      const target = entities.get(targetId);
      const targetBuilding = target === undefined ? buildings.get(targetId) : undefined;
      if (target === undefined && targetBuilding === undefined) continue;
      if (targetBuilding === undefined && target === undefined) continue;
      const to = { x: 0, y: 0 };
      if (target !== undefined) {
        const display = interp.displayOf(targetId) ?? { x: target.x, y: target.y };
        to.x = display.x;
        to.y = display.y;
      } else if (targetBuilding !== undefined) {
        to.x = targetBuilding.x + targetBuilding.width / 2;
        to.y = targetBuilding.y + targetBuilding.height / 2;
      }
      const from = interp.displayOf(id) ?? { x: entity.x, y: entity.y };
      ctx.beginPath();
      ctx.moveTo(this.camera.worldToScreenX(from.x, this.width), this.camera.worldToScreenY(from.y, this.height));
      ctx.lineTo(this.camera.worldToScreenX(to.x, this.width), this.camera.worldToScreenY(to.y, this.height));
      ctx.strokeStyle = ATTACK_LINE_COLOR;
      ctx.lineWidth = ATTACK_LINE_WIDTH_PX;
      ctx.stroke();
    }
  }

  /**
   * 建造光束（铁锈战争式）：建造者 → 施工点脚印中心的绿色双层光束（外辉光 + 内芯），
   * 亮度随时间缓慢脉动；施工点再叠一圈脉冲光环。数据源是订单快照的 build 类型当前
   * 订单（destinationX/Y = 服务端下发的脚印中心），订单完成/失败后帧停更、快照清空，
   * 光束自然消失——不需要客户端维护任何建造状态。
   */
  private drawBuildBeams(ctx: CanvasRenderingContext2D, now: number): void {
    const pulse = 0.75 + 0.25 * Math.sin(now / 240);
    for (const [hostId, snapshot] of componentOrderSnapshots) {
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
    const self = selfOwnerId();
    for (const entity of entities.values()) {
      if (entity.dimensionId !== dimension) continue;
      // #2 旋转：优先用 interp 的显示旋转（最短弧插值 + 转速预测），缺席回退实体 rotation
      const rotation = interp.rotOf(entity.id) ?? entity.rotation;
      const display = interp.displayOf(entity.id) ?? { x: entity.x, y: entity.y };
      const sx = this.camera.worldToScreenX(display.x, this.width);
      const sy = this.camera.worldToScreenY(display.y, this.height);
      const cull = Math.max(entity.radius * ts, ts) * 2;
      if (sx < -cull || sx > this.width + cull || sy < -cull || sy > this.height + cull) continue;
      // #12 关系色：非我方单位默认渲染叠染关系色（我方保持原贴图）；选中圈同色
      const sideColor = sideColorOf(entity, self);
      const tint = sideTintOf(entity, self);
      drawEntity(ctx, { ...entity, rotation }, sx, sy, ts, now, tint);
      if (selectedIds.value.includes(entity.id)) {
        drawSelectionRing(
          ctx,
          sx,
          sy,
          entity.radius * ts * 1.15,
          sideColor,
        );
      }
      // #3 炮塔：坦克等带炮塔单位在车体之上叠炮塔，朝向取 interp 的显示值（车体贴图
      // 路径与矢量路径都走到这里——贴图只含车体，不含炮塔）
      if (entity.turretRotation !== null && turretVisible(entity.typeName)) {
        const turret = interp.turretOf(entity.id) ?? entity.turretRotation;
        drawTurret(
          ctx,
          sx,
          sy,
          turret,
          entity.radius * ts * 2.4,
          capsOfType(entity.typeName).turretTextureUrl,
          tint,
        );
      }
      // #11 血条/盾条贴在脚下；宽度 = 直径×1.5（钳最小 18px）
      this.drawBars(
        ctx,
        sx - Math.max(entity.radius * 1.5 * ts, 9),
        sy + entity.radius * ts + 2,
        Math.max(entity.radius * 3 * ts, 18),
        entity.health,
        entity.shield,
        entity.maxHealth,
        entity.maxShield,
        entity.portals,
        entity.carriers,
        now,
      );
    }
  }

  /**
   * 飞行子弹：只同步服务端样本，不做任何向前外推。服务端每 100ms 一帧推该维度全部存活
   * 子弹的绝对状态（位置/朝向）；这里把上一帧样本到当前帧样本之间按 100ms 线性滑动（与
   * 实体 interp 同一节奏），朝向同样沿最短弧滑动，所以 10Hz 的更新在 60fps 下是平滑的。
   * 服务端在命中前最后一帧发的是接触点，下一帧子弹和目标一起消失，所以子弹画到敌人边缘就停、
   * 不会穿过去；代价是显示比服务端晚约 1 tick（和实体一样）。首帧没有上一帧样本，子弹先在
   * 本帧位置出现，下一帧才开始滑动。
   * 贴图沿用注册表 bullet 条目的 textureUrl（贴图朝上 = 飞行方向，旋转与实体同一 spriteAngle
   * 约定）；有贴图的子弹按贴图**自然像素尺寸 × 相机缩放**绘制（zoom=1 时 1:1，和实体一样随
   * tileSize 缩放），所以子弹视觉大小完全由服务端贴图自身宽高决定，客户端不写死尺寸、也不
   * 针对某个子弹类型/实例做特殊处理。贴图未就绪或旧服务端没有该条目时回退成小弹丸 + 尾迹
   * （同样随相机缩放），任何子弹都不会「隐形」。子弹不参与选中/血条/炮塔层。
   * 兜底：超过 STALE_MS 没被任何 bullets 帧刷新过的行直接删除——服务端清空帧会连发几 tick，
   * 但若极端情况下都没送达（或目标消失后停发），客户端也不能永久留着一个冻结的幽灵弹；正常
   * 存活子弹每 100ms 都会被整帧刷新一次。
   */
  private drawBullets(ctx: CanvasRenderingContext2D, now: number): void {
    const dimension = currentDimensionId.value;
    const ts = this.camera.tileSize;
    const staleMs = 1000;
    // 贴图自然像素 → 屏幕像素：zoom=1（tileSize=BASE_TILE_PX）时 1:1，随相机缩放等比变化。
    const zoomScale = ts / BASE_TILE_PX;
    const cull = Math.max(ts, 24);
    for (const bullet of bullets.values()) {
      if (now - bullet.receivedAt > staleMs) {
        bullets.delete(bullet.id);
        continue;
      }
      if (bullet.dimensionId !== dimension) continue;
      // 样本间滑动：pos(t) = 滑动起点 + (本帧样本 - 起点) × 进度（rotation 0 = +X 东）。
      const slideT = Math.min(Math.max((now - bullet.receivedAt) / interp.SLIDE_MS, 0), 1);
      const worldX = bullet.fromX + (bullet.x - bullet.fromX) * slideT;
      const worldY = bullet.fromY + (bullet.y - bullet.fromY) * slideT;
      const radians = (bullet.fromRotation + bullet.rotationDelta * slideT) * Math.PI * 2;
      const sx = this.camera.worldToScreenX(worldX, this.width);
      const sy = this.camera.worldToScreenY(worldY, this.height);
      if (sx < -cull || sy < -cull || sx > this.width + cull || sy > this.height + cull) {
        continue;
      }
      const textureUrl = capsOfType(bullet.typeName).textureUrl;
      const texture = textureUrl === undefined ? null : loadTexture(resolveTextureUrl(textureUrl));
      ctx.save();
      ctx.translate(sx, sy);
      // 精灵局部朝上（-y）→ 飞行方向（rotation=0 朝 +X）：与 drawEntity 同一基准偏移
      ctx.rotate(radians + Math.PI / 2);
      if (texture !== null) {
        // 贴图自然像素 × 相机缩放；宽高比即贴图自身比例（视觉大小只由贴图决定）
        const w = texture.naturalWidth * zoomScale;
        const h = texture.naturalHeight * zoomScale;
        ctx.drawImage(texture, -w / 2, -h / 2, w, h);
      } else {
        // 回退：深色描边小弹丸 + 身后短尾迹（局部 +y = 飞行反方向），尺寸同样随相机缩放
        const r = 2.2 * zoomScale;
        ctx.fillStyle = "rgba(255, 196, 84, 0.5)";
        ctx.fillRect(-r * 0.55, 0, r * 1.1, 4 * zoomScale);
        ctx.fillStyle = "#2a1a10";
        ctx.beginPath();
        ctx.arc(0, 0, r + zoomScale, 0, Math.PI * 2);
        ctx.fill();
        ctx.fillStyle = "#ffd45c";
        ctx.beginPath();
        ctx.arc(0, 0, r, 0, Math.PI * 2);
        ctx.fill();
      }
      ctx.restore();
    }
  }

  /**
   * 炮塔射程圈：每个选中的、注册表下发了 turretRange 的单位（实体与建筑同理；
   * 与是否画炮塔材质无关）以显示位置为圆心画一圈空心圆，半径 = 注册表下发的 turretRange（瓦 ×
   * tileSize），阵营色 × 低透明度细线。注册表没下发射程的类型不画（客户端不猜公式）。
   */
  private drawTurretRanges(ctx: CanvasRenderingContext2D): void {
    const dimension = currentDimensionId.value;
    const ts = this.camera.tileSize;
    const self = selfOwnerId();
    for (const id of selectedIds.value) {
      const entity = entities.get(id);
      const building = entity === undefined ? buildings.get(id) : undefined;
      const unit = entity ?? building;
      // 圆心：实体取插值显示位置，建筑取占地中心
      const range = turretRangeOf(unit?.typeName ?? "");
      if (unit === undefined || range === null) continue;
      if (unit.dimensionId !== dimension) continue;
      // 射程圈只看注册表有没有下发射程：与「画不画炮塔材质」无关（士兵、恶魔这类没有专属
      // 炮塔材质的单位同样有武器，选中时也要看到射程圈）
      const center =
        entity !== undefined
          ? (interp.displayOf(id) ?? { x: entity.x, y: entity.y })
          : { x: (building?.x ?? 0) + (building?.width ?? 0) / 2, y: (building?.y ?? 0) + (building?.height ?? 0) / 2 };
      ctx.beginPath();
      ctx.arc(
        this.camera.worldToScreenX(center.x, this.width),
        this.camera.worldToScreenY(center.y, this.height),
        range * ts,
        0,
        Math.PI * 2,
      );
      ctx.strokeStyle = withAlpha(sideColorOf(unit, self), TURRET_RANGE_LINE_ALPHA);
      ctx.lineWidth = TURRET_RANGE_LINE_WIDTH_PX;
      ctx.stroke();
    }
  }

  /**
   * #11 血条/盾条：底黑 + 红（生命）+ 蓝（护盾），血条在盾条上方；非满血才画血条、
   * 非满盾才画盾条（满血满盾 = 不画），上限缺席不画对应条。
   * 传送门能量条接在血/盾条下方（见 drawFlowBar）：宿主挂几个传送门就画几根；显示值取
   * flow.displayFlow（样本间匀速滑动，见 flow.ts）。
   * 载员容量条接在最下方（见 drawCapacityBar）：只在载有乘员时画，空舱不画。
   */
  private drawBars(
    ctx: CanvasRenderingContext2D,
    x: number,
    y: number,
    widthPx: number,
    health: string,
    shield: string,
    maxHealth: string | null | undefined,
    maxShield: string | null | undefined,
    portals: readonly OcPortalDetail[] | null | undefined,
    carriers: readonly OcCarrierDetail[] | null | undefined,
    nowMs: number,
  ): void {
    const maxHp = Number(maxHealth ?? NaN);
    const maxSp = Number(maxShield ?? NaN);
    const hp = Number(health);
    const sp = Number(shield);
    const h = Math.max(3, widthPx * 0.12);
    const gap = 2;
    let top = y;
    if (Number.isFinite(maxHp) && maxHp > 0 && hp < maxHp) {
      ctx.fillStyle = "#101010";
      ctx.fillRect(x, top, widthPx, h);
      ctx.fillStyle = "#d04040";
      ctx.fillRect(x, top, widthPx * Math.min(1, Math.max(0, hp / maxHp)), h);
      top += h + gap;
    }
    if (Number.isFinite(maxSp) && maxSp > 0 && sp < maxSp) {
      ctx.fillStyle = "#101010";
      ctx.fillRect(x, top, widthPx, h);
      ctx.fillStyle = "#4080e0";
      ctx.fillRect(x, top, widthPx * Math.min(1, Math.max(0, sp / maxSp)), h);
      top += h + gap;
    }
    for (const portal of portals ?? []) {
      top = drawFlowBar(ctx, flow.displayFlow(portal.id, nowMs), portal.maxFlow, x, top, widthPx);
    }
    for (const carrier of carriers ?? []) {
      // 空舱不画：没有乘客时这根条没有信息量，空卡车脚下保持干净。
      if (carrier.cargo.length === 0) continue;
      top = drawCapacityBar(ctx, carrier.usedSpace, carrier.maxSize, x, top, widthPx);
    }
  }

  /**
   * 建造放置 ghost。正常建造按配方的输出建筑解析（配方条目 output → 建筑条目），创造放置直接
   * 用建筑类型；有 footprint 时画真实占地 + 建筑贴图 + 逐格可建状态，旧服务端没有 footprint
   * 时保留原来的虚线占位框。单位放置 ghost 不变。
   */
  private drawGhost(ctx: CanvasRenderingContext2D): void {
    if (!this.input.inside) return;
    const world = {
      x: this.camera.screenToWorldX(this.input.mouseX, this.width),
      y: this.camera.screenToWorldY(this.input.mouseY, this.height),
    };
    const recipe = buildPlacing.value;
    if (recipe !== null) {
      const tile = tileOf(world.x, world.y);
      const recipeCaps = capsOfType(recipe);
      const outputCaps = recipeCaps.output === undefined ? {} : capsOfType(recipeCaps.output);
      const footprint = outputCaps.footprint ?? recipeCaps.footprint;
      if (footprint !== undefined) {
        this.drawBuildingPreview(
          ctx,
          currentDimensionId.value,
          tile,
          footprint,
          outputCaps.tilesCanBeOn ?? recipeCaps.tilesCanBeOn ?? [],
          outputCaps.textureUrl,
        );
        return;
      }
      // 旧服务端/未加载注册表：没有 footprint 信息，退回原虚线占位框（1×1）
      const legacy = DEFAULT_FOOTPRINT;
      const sx = this.camera.worldToScreenX(tile.x, this.width);
      const sy = this.camera.worldToScreenY(tile.y, this.height);
      ctx.strokeStyle = this.accent();
      ctx.setLineDash([4, 3]);
      ctx.lineWidth = 2;
      ctx.strokeRect(sx, sy, legacy.width * this.camera.tileSize, legacy.height * this.camera.tileSize);
      ctx.setLineDash([]);
      return;
    }
    const placing = creativePlacing.value;
    if (placing === null) return;
    if (placing.kind === "building") {
      const tile = tileOf(world.x, world.y);
      const caps = capsOfType(placing.name);
      if (caps.footprint !== undefined) {
        this.drawBuildingPreview(
          ctx,
          currentDimensionId.value,
          tile,
          caps.footprint,
          caps.tilesCanBeOn ?? [],
          caps.textureUrl,
        );
        return;
      }
      // 旧服务端没有 footprint：保留原来的占位框（未加载区块按红色提示）
      const accent = this.accent();
      const footprint = DEFAULT_FOOTPRINT;
      const sx = this.camera.worldToScreenX(tile.x, this.width);
      const sy = this.camera.worldToScreenY(tile.y, this.height);
      const widthPx = footprint.width * this.camera.tileSize;
      const heightPx = footprint.height * this.camera.tileSize;
      const loaded =
        chunks.readyChunk(
          currentDimensionId.value,
          Math.floor(tile.x / CHUNK_TILES),
          Math.floor(tile.y / CHUNK_TILES),
        ) !== null;
      const color = loaded ? accent : HOSTILE_COLOR;
      ctx.fillStyle = withAlpha(color, loaded ? 0.15 : 0.28);
      ctx.fillRect(sx, sy, widthPx, heightPx);
      ctx.strokeStyle = color;
      ctx.setLineDash([4, 3]);
      ctx.lineWidth = 2;
      ctx.strokeRect(sx, sy, widthPx, heightPx);
      ctx.setLineDash([]);
      return;
    }
    // 单位放置 ghost：光标处半径 0.5 瓦的虚线圆 + 右上角数量标签
    const sx = this.camera.worldToScreenX(world.x, this.width);
    const sy = this.camera.worldToScreenY(world.y, this.height);
    ctx.beginPath();
    ctx.arc(sx, sy, this.camera.tileSize * 0.5, 0, Math.PI * 2);
    ctx.strokeStyle = this.accent();
    ctx.setLineDash([4, 3]);
    ctx.lineWidth = 2;
    ctx.stroke();
    ctx.setLineDash([]);
    ctx.fillStyle = this.accent();
    ctx.font = "11px sans-serif";
    ctx.textAlign = "left";
    ctx.fillText(`×${placing.count}`, sx + this.camera.tileSize * 0.6, sy - this.camera.tileSize * 0.4);
  }

  /**
   * 建造预览：在占地矩形里先画半透明建筑贴图（材质/大小），再逐格叠加可建状态：
   * 绿 = 可建（地块标签匹配且没有被建筑占用）；红 = 不可建（地块不符或已被建筑占用）；
   * 黄 = 未知（区块未就绪 / 旧服务端没有地块标签，不去猜可建）。轮廓与角标按整体结果着色。
   */
  private drawBuildingPreview(
    ctx: CanvasRenderingContext2D,
    dimensionId: number,
    tile: { x: number; y: number },
    footprint: { width: number; height: number },
    requiredTags: readonly string[],
    textureUrl: string | undefined,
  ): void {
    const ts = this.camera.tileSize;
    const sx = this.camera.worldToScreenX(tile.x, this.width);
    const sy = this.camera.worldToScreenY(tile.y, this.height);
    const widthPx = footprint.width * ts;
    const heightPx = footprint.height * ts;
    // 建筑贴图：半透明，让下面的地形与逐格色块仍可读
    const texture = textureUrl === undefined ? null : loadTexture(resolveTextureUrl(textureUrl));
    if (texture !== null) {
      ctx.save();
      ctx.globalAlpha = 0.62;
      ctx.drawImage(texture, sx, sy, widthPx, heightPx);
      ctx.restore();
    }
    const cellW = widthPx / footprint.width;
    const cellH = heightPx / footprint.height;
    let anyBad = false;
    let anyUnknown = false;
    for (let dy = 0; dy < footprint.height; dy += 1) {
      for (let dx = 0; dx < footprint.width; dx += 1) {
        const tx = tile.x + dx;
        const ty = tile.y + dy;
        const tags = chunks.tileTagsAt(dimensionId, tx, ty);
        const cx = sx + dx * cellW;
        const cy = sy + dy * cellH;
        let fill: string;
        if (tags === null) {
          anyUnknown = true;
          fill = "rgba(245, 158, 11, 0.30)";
        } else if (this.buildingCoversTile(dimensionId, tx, ty)) {
          anyBad = true;
          fill = "rgba(239, 68, 68, 0.52)";
        } else if (requiredTags.length > 0 && !tags.some((tag) => requiredTags.includes(tag))) {
          anyBad = true;
          fill = "rgba(239, 68, 68, 0.38)";
        } else {
          fill = "rgba(74, 222, 128, 0.28)";
        }
        ctx.fillStyle = fill;
        ctx.fillRect(cx, cy, cellW, cellH);
        ctx.strokeStyle = "rgba(10, 12, 16, 0.35)";
        ctx.lineWidth = 1;
        ctx.strokeRect(cx + 0.5, cy + 0.5, Math.max(0, cellW - 1), Math.max(0, cellH - 1));
      }
    }
    const outline = anyBad ? "#ef4444" : anyUnknown ? "#f59e0b" : "#4ade80";
    ctx.strokeStyle = outline;
    ctx.setLineDash([4, 3]);
    ctx.lineWidth = 2;
    ctx.strokeRect(sx, sy, widthPx, heightPx);
    ctx.setLineDash([]);
    const label = anyBad
      ? i18n.global.t("oc.game.build.ghostBlocked")
      : anyUnknown
        ? i18n.global.t("oc.game.build.ghostUnknown")
        : i18n.global.t("oc.game.build.ghostOk");
    ctx.save();
    ctx.font = "12px sans-serif";
    const chipW = ctx.measureText(label).width + 12;
    const chipH = 19;
    const chipX = Math.max(2, Math.min(sx, this.width - chipW - 2));
    const chipY =
      sy >= chipH + 6 ? sy - chipH - 4 : Math.min(this.height - chipH - 2, sy + heightPx + 4);
    ctx.fillStyle = "rgba(10, 12, 16, 0.82)";
    ctx.fillRect(chipX, chipY, chipW, chipH);
    ctx.fillStyle = outline;
    ctx.textAlign = "left";
    ctx.textBaseline = "middle";
    ctx.fillText(label, chipX + 6, chipY + chipH / 2 + 0.5);
    ctx.restore();
  }

  /** 该格是否已被某座建筑（含施工工地）占用；只看客户端已知建筑，未加载区块按未知渲染。 */
  private buildingCoversTile(dimensionId: number, tileX: number, tileY: number): boolean {
    for (const building of buildings.values()) {
      if (building.dimensionId !== dimensionId) continue;
      if (
        tileX >= building.x &&
        tileX < building.x + building.width &&
        tileY >= building.y &&
        tileY < building.y + building.height
      ) {
        return true;
      }
    }
    return false;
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
