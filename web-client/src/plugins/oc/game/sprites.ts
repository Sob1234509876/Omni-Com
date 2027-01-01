import type { GameBuilding, GameEntity } from "./state";
import { ANIMATED_TYPES, HOSTILE_COLOR, HOSTILE_TYPES } from "./constants";
import { capsOfType } from "./registry";
import { tintedSprite } from "./teamTint";
import { loadTexture, resolveTextureUrl } from "./textures";

/**
 * Canvas 矢量精灵：把 textures-draft/entities/*.svg 的造型配色移植成 path 绘制。
 * 精灵在 64×64 的局部坐标系里「朝上」绘制（与服务端 rotationOf 的 atan2 约定对齐：
 * 调用方统一 rotate(rotation*2π + π/2) —— rotation=0（朝 +X/东）时精灵转到朝右）。
 * 炮塔独立绘制（见 drawTurret，朝向由 render 层从 interp 取显示值）；带 animated 标记
 * （ANIMATED_TYPES）的类型两帧循环轻微浮动。
 * 服务端在 registry 条目下发 textureUrl 且贴图已加载时优先贴图路径（造型配色由
 * 贴图自带，类型专属矢量逻辑跳过）；未就绪/加载失败/字段缺席完整走矢量回退。炮塔层
 * 同理优先 registry 的 turretTextureUrl（tank-turret / turret-post-turret 贴图），未就绪
 * 时回退旧矢量炮塔。
 * 关系色叠染（#12）：调用方传入 tint（非我方的关系色；我方为 null）时，贴图/矢量先画进
 * 离屏 canvas 再 source-atop 叠色（结果缓存，见 teamTint），多张同一贴图共用缓存；炮塔
 * 随本体同色。建筑同理。
 */

/** SVG 图形主体半径（64 视箱内），实体像素半径 / 此值 = 绘制缩放 */
const SPRITE_HALF = 26;

/**
 * 关系色缓存的光栅倍率：64 视箱按 2× 光栅化（128×128），最大缩放（zoom=3）下贴图/矢量
 * 仍接近原生清晰度；主画布绘制坐标仍是 64 逻辑像素，缓存只提升采样密度。
 */
const TINT_RASTER = 2;
const TINT_SPRITE_PX = 64 * TINT_RASTER;

/** rotation（圈）→ 精灵局部坐标系的旋转角（弧度，含朝上 → 朝 +X 的 π/2 基准偏移） */
function spriteAngle(rotationTurns: number): number {
  return rotationTurns * Math.PI * 2 + Math.PI / 2;
}

/** 位移向量（瓦片）→ 朝向角（圈，与服务端 rotationOf 同式） */
export function rotationOfTurns(dx: number, dy: number): number {
  const radians = Math.atan2(dy, dx);
  return radians / (Math.PI * 2);
}

/* ---------- 帧动画 ---------- */

const ANIM_FRAME_MS = 400;

/** 两帧动画：ANIMATED_TYPES 或注册表 animated 提示按 400ms 翻转，其余恒 0 */
export function entityFrame(typeName: string, nowMs: number): 0 | 1 {
  if (!ANIMATED_TYPES.has(typeName) && capsOfType(typeName).animated !== true) {
    return 0;
  }
  return Math.floor(nowMs / ANIM_FRAME_MS) % 2 === 0 ? 0 : 1;
}

/* ---------- 基元 ---------- */

function rr(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  r: number,
): void {
  ctx.beginPath();
  ctx.roundRect(x, y, w, h, r);
  ctx.fill();
}

function circle(ctx: CanvasRenderingContext2D, x: number, y: number, r: number): void {
  ctx.beginPath();
  ctx.arc(x, y, r, 0, Math.PI * 2);
  ctx.fill();
}

function ellipse(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  rx: number,
  ry: number,
): void {
  ctx.beginPath();
  ctx.ellipse(x, y, rx, ry, 0, 0, Math.PI * 2);
  ctx.fill();
}

function rect(ctx: CanvasRenderingContext2D, x: number, y: number, w: number, h: number): void {
  ctx.fillRect(x, y, w, h);
}

/* ---------- 各类型精灵（局部 64×64，朝上；移植自 textures-draft SVG） ---------- */

function drawPlayer(ctx: CanvasRenderingContext2D): void {
  ctx.fillStyle = "#6d8fc3"; rr(ctx, 22, 8, 20, 14, 4); // 兜帽
  ctx.fillStyle = "#3f6fb5"; rr(ctx, 20, 18, 24, 30, 10); // 身体
  circle(ctx, 17, 32, 5); circle(ctx, 47, 32, 5); // 手臂
  ctx.fillStyle = "#e0b34c"; rr(ctx, 18, 26, 8, 5, 2); rr(ctx, 38, 26, 8, 5, 2); // 护肩
  ctx.fillStyle = "#f4c542"; circle(ctx, 32, 30, 11); // 头盔
  ctx.fillStyle = "#d9ad34"; ellipse(ctx, 32, 30, 14, 4); // 盔檐
  ctx.fillStyle = "#f7d76d"; rr(ctx, 28, 24, 8, 3, 1.5); // 盔顶高光
}

function drawBaseTruck(ctx: CanvasRenderingContext2D): void {
  ctx.fillStyle = "#2b2b2b"; // 四轮
  rr(ctx, 10, 8, 10, 12, 3); rr(ctx, 44, 8, 10, 12, 3);
  rr(ctx, 10, 44, 10, 12, 3); rr(ctx, 44, 44, 10, 12, 3);
  ctx.fillStyle = "#5a7d9a"; rr(ctx, 14, 6, 36, 52, 8); // 车体
  ctx.fillStyle = "#bcd8e8"; rr(ctx, 17, 10, 30, 14, 4); // 驾驶舱风挡
  ctx.fillStyle = "#8a99a6"; rr(ctx, 18, 30, 28, 24, 4); // 货台
  ctx.fillStyle = "#b98a4a"; rr(ctx, 22, 34, 20, 16, 2); // 货箱
  ctx.strokeStyle = "#8a6a34"; ctx.lineWidth = 2;
  ctx.beginPath(); ctx.moveTo(22, 34); ctx.lineTo(42, 34); ctx.stroke();
  ctx.fillStyle = "#e8c14a"; rect(ctx, 16, 26, 32, 3); // 标识条
}

function drawBuilderUnit(ctx: CanvasRenderingContext2D): void {
  ctx.fillStyle = "#e08a2e"; rr(ctx, 21, 18, 22, 28, 9); // 橙背心身体
  circle(ctx, 17, 32, 5); circle(ctx, 47, 32, 5); // 手臂
  ctx.fillStyle = "#e8e4da"; circle(ctx, 32, 28, 10); // 白盔
  ctx.fillStyle = "#d5d0c4"; ellipse(ctx, 32, 28, 13, 3.5); // 盔檐
  // 扳手（斜置）
  ctx.save();
  ctx.translate(46, 40); ctx.rotate(Math.PI / 4);
  ctx.strokeStyle = "#8a8f98"; ctx.lineWidth = 3;
  ctx.beginPath(); ctx.moveTo(0, 0); ctx.lineTo(0, 14); ctx.stroke();
  ctx.beginPath(); ctx.moveTo(-5, -4); ctx.lineTo(5, -4); ctx.stroke();
  ctx.restore();
  ctx.fillStyle = "#f2a94f"; rr(ctx, 24, 20, 16, 6, 3); // 背心高光
}

function drawSoldier(ctx: CanvasRenderingContext2D): void {
  ctx.fillStyle = "#4a5d3a"; rr(ctx, 20, 16, 24, 32, 10); // 军绿身体
  circle(ctx, 16, 32, 5); circle(ctx, 48, 32, 5); // 手臂
  ctx.fillStyle = "#333333"; rr(ctx, 30, 8, 5, 26, 2); // 步枪
  ctx.fillStyle = "#2a2a2a"; rr(ctx, 26, 14, 12, 5, 2); // 枪托
  ctx.fillStyle = "#5a6b45"; circle(ctx, 32, 26, 11); // 头盔
  ctx.fillStyle = "#4a5d3a"; ellipse(ctx, 32, 26, 14, 4); // 盔檐
  ctx.fillStyle = "#6b7a55"; circle(ctx, 32, 24, 3); // 盔顶
}

function drawZombie(ctx: CanvasRenderingContext2D): void {
  ctx.fillStyle = "#5a6a4e"; rr(ctx, 21, 18, 22, 30, 9); // 灰绿躯干
  circle(ctx, 17, 33, 5); circle(ctx, 47, 33, 5); // 垂臂
  ctx.fillStyle = "#7a8a66"; circle(ctx, 32, 26, 10); // 头
  ctx.fillStyle = "#48553e"; ellipse(ctx, 32, 26, 12, 3.5);
  ctx.fillStyle = HOSTILE_COLOR; // 红眼（敌对标识）
  circle(ctx, 28, 25, 1.8); circle(ctx, 36, 25, 1.8);
}

function drawDemon(ctx: CanvasRenderingContext2D): void {
  ctx.fillStyle = "#8a2020";
  // 双角
  ctx.beginPath();
  ctx.moveTo(22, 18); ctx.lineTo(14, 4); ctx.lineTo(26, 12); ctx.closePath(); ctx.fill();
  ctx.beginPath();
  ctx.moveTo(42, 18); ctx.lineTo(50, 4); ctx.lineTo(38, 12); ctx.closePath(); ctx.fill();
  ctx.fillStyle = "#b02828"; rr(ctx, 20, 16, 24, 32, 10); // 红躯干
  circle(ctx, 16, 33, 5); circle(ctx, 48, 33, 5);
  ctx.fillStyle = "#d04040"; circle(ctx, 32, 26, 10); // 头
  ctx.fillStyle = "#f4c542"; // 黄眼
  circle(ctx, 28, 24, 2); circle(ctx, 36, 24, 2);
}

function drawHellhound(ctx: CanvasRenderingContext2D): void {
  ctx.fillStyle = "#3a2a4a"; // 四足（暗紫）
  rr(ctx, 14, 20, 8, 18, 3); rr(ctx, 42, 20, 8, 18, 3);
  rr(ctx, 16, 44, 8, 12, 3); rr(ctx, 40, 44, 8, 12, 3);
  ctx.fillStyle = "#4a3a5a"; rr(ctx, 14, 18, 36, 26, 10); // 长躯干
  ctx.fillStyle = "#5a4870"; circle(ctx, 46, 22, 9); // 头（前位）
  ctx.fillStyle = HOSTILE_COLOR;
  circle(ctx, 48, 19, 1.8); circle(ctx, 43, 19, 1.8); // 红眼
  ctx.fillStyle = "#2a1a3a"; rr(ctx, 50, 18, 8, 6, 2); // 吻部
}

function drawDefault(ctx: CanvasRenderingContext2D): void {
  ctx.fillStyle = "#9aa0aa"; circle(ctx, 32, 32, 20);
  ctx.fillStyle = "#606870"; circle(ctx, 32, 32, 12);
}

const SPRITE_PAINTERS: Record<string, (ctx: CanvasRenderingContext2D) => void> = {
  "oc.engine.entity.player": drawPlayer,
  "oc.testplugin.entity.base-truck": drawBaseTruck,
  "oc.testplugin.entity.builder-unit": drawBuilderUnit,
  "oc.testplugin.entity.soldier": drawSoldier,
  "oc.testplugin.entity.zombie": drawZombie,
  "oc.testplugin.entity.demon": drawDemon,
  "oc.testplugin.entity.hellhound": drawHellhound,
};

/* ---------- 炮塔 ---------- */

/**
 * 炮塔（#3）：坦克与炮台共用，在车体/底座之后按独立朝向叠加。优先画注册表下发的
 * 炮塔层贴图（turretTextureUrl → /public/oc/texture?kind=turret&name=...，64×64 视箱，
 * 中心 (32,32)、炮管朝上），贴图未就绪/加载失败/地址缺席时回退旧矢量炮塔（dome + 炮管）。
 * 两者都在 64×64 局部坐标系里「朝上」绘制后绕中心按朝向旋转。
 * sizePx = 炮塔局部 64 盒的边长（像素）；textureUrl 是炮塔贴图的相对路径（缺席 = 矢量）。
 * tint = 关系色（非我方时与本体同色叠染；null = 保持原色）。
 */
export function drawTurret(
  ctx: CanvasRenderingContext2D,
  sx: number,
  sy: number,
  rotationTurns: number,
  sizePx: number,
  textureUrl?: string,
  tint: string | null = null,
): void {
  const scale = sizePx / 64;
  // 贴图就绪时：与 drawEntity 同样的「translate → rotate → scale」局部 64×64 中心对齐，
  // 直接 drawImage 到 (-32,-32)（等价 translate(-32,-32) 后画 0,0,64,64），绕 (32,32) 旋转。
  if (textureUrl !== undefined) {
    const texture = loadTexture(resolveTextureUrl(textureUrl));
    if (texture !== null) {
      const sprite =
        tint === null
          ? texture
          : tintedSprite(
              `turret-tex:${textureUrl}`,
              TINT_SPRITE_PX,
              TINT_SPRITE_PX,
              tint,
              (c) => {
                c.scale(TINT_RASTER, TINT_RASTER);
                c.drawImage(texture, 0, 0, 64, 64);
              },
            );
      ctx.save();
      ctx.translate(sx, sy);
      ctx.rotate(spriteAngle(rotationTurns));
      ctx.scale(scale, scale);
      ctx.drawImage(sprite, -32, -32, 64, 64);
      ctx.restore();
      return;
    }
  }
  const vector =
    tint === null
      ? null
      : tintedSprite("turret-vec", TINT_SPRITE_PX, TINT_SPRITE_PX, tint, (c) => {
          c.scale(TINT_RASTER, TINT_RASTER);
          drawTankTurret(c);
        });
  ctx.save();
  ctx.translate(sx, sy);
  ctx.rotate(spriteAngle(rotationTurns));
  ctx.scale(scale, scale);
  if (vector !== null) {
    ctx.drawImage(vector, -32, -32, 64, 64);
  } else {
    ctx.translate(-32, -32);
    drawTankTurret(ctx);
  }
  ctx.restore();
}

function drawTankTurret(ctx: CanvasRenderingContext2D): void {
  ctx.fillStyle = "#4d5836"; rr(ctx, 26, 4, 12, 30, 3); // 炮管
  ctx.fillStyle = "#3a4229"; rect(ctx, 28, 4, 8, 4); // 炮口制退器
  ctx.fillStyle = "#77865a"; circle(ctx, 32, 40, 15); // 炮塔 dome
  ctx.fillStyle = "#8a9a6a"; circle(ctx, 32, 40, 9);
  ctx.fillStyle = "#5d6b40"; rr(ctx, 26, 36, 12, 4, 2); // 舱盖
}

function drawTankHull(ctx: CanvasRenderingContext2D): void {
  ctx.fillStyle = "#3a3a3a"; rr(ctx, 6, 6, 12, 52, 5); rr(ctx, 46, 6, 12, 52, 5); // 两侧履带
  ctx.strokeStyle = "#4d4d4d"; ctx.lineWidth = 2;
  ctx.beginPath();
  for (const x of [8, 48]) {
    for (const y of [12, 22, 32, 42, 52]) {
      ctx.moveTo(x, y); ctx.lineTo(x + 8, y);
    }
  }
  ctx.stroke();
  ctx.fillStyle = "#6b7a4a"; rr(ctx, 18, 10, 28, 44, 7); // 橄榄车体
  ctx.strokeStyle = "#7d8c5a"; ctx.lineWidth = 3;
  ctx.beginPath(); ctx.moveTo(18, 18); ctx.lineTo(46, 18); ctx.stroke();
  ctx.fillStyle = "#5d6b40"; circle(ctx, 32, 46, 6); // 尾部标识
}

/* ---------- 实体主入口 ---------- */

/** 矢量实体（含坦克车体；炮塔另画）——坐标在 64×64 局部视箱内，原点 (0,0) */
function paintEntityVector(ctx: CanvasRenderingContext2D, typeName: string): void {
  if (typeName === "oc.testplugin.entity.tank") {
    drawTankHull(ctx);
  } else {
    (SPRITE_PAINTERS[typeName] ?? drawDefault)(ctx);
  }
}

export function drawEntity(
  ctx: CanvasRenderingContext2D,
  entity: GameEntity,
  sx: number,
  sy: number,
  tileSize: number,
  nowMs: number,
  tint: string | null = null,
): void {
  const scale = (entity.radius * tileSize) / SPRITE_HALF;
  const frame = entityFrame(entity.typeName, nowMs);
  const bob = frame === 1 ? entity.radius * tileSize * 0.08 : 0;

  // 服务端下发贴图路径：类型名 → registry textureUrl，已加载的 Image 在同一局部
  // 64×64 坐标系按现有 rotation/动画铺贴图；造型配色/炮塔/敌对红眼都由贴图自带，
  // 类型专属矢量逻辑（tank 炮塔独立旋转等）跳过，选中圈仍由 render 层画在贴图外层。
  // 加载中返回 null = 本帧走下方矢量回退，下一帧再试；失败/字段缺席永久回退。
  const textureUrl = capsOfType(entity.typeName).textureUrl;
  if (textureUrl !== undefined) {
    const texture = loadTexture(resolveTextureUrl(textureUrl));
    if (texture !== null) {
      const sprite =
        tint === null
          ? texture
          : tintedSprite(
              `entity-tex:${textureUrl}`,
              TINT_SPRITE_PX,
              TINT_SPRITE_PX,
              tint,
              (c) => {
                c.scale(TINT_RASTER, TINT_RASTER);
                c.drawImage(texture, 0, 0, 64, 64);
              },
            );
      ctx.save();
      ctx.translate(sx, sy - bob);
      ctx.rotate(spriteAngle(entity.rotation));
      ctx.scale(scale, scale);
      ctx.drawImage(sprite, -32, -32, 64, 64);
      ctx.restore();
      return;
    }
  }

  // 敌对地面红圈标记（敌对阵营红色系）
  if (HOSTILE_TYPES.has(entity.typeName)) {
    ctx.strokeStyle = HOSTILE_COLOR;
    ctx.globalAlpha = 0.55;
    ctx.lineWidth = Math.max(1, tileSize * 0.06);
    ctx.beginPath();
    ctx.arc(sx, sy, entity.radius * tileSize * 1.15, 0, Math.PI * 2);
    ctx.stroke();
    ctx.globalAlpha = 1;
  }

  const vector =
    tint === null
      ? null
      : tintedSprite(`entity-vec:${entity.typeName}`, TINT_SPRITE_PX, TINT_SPRITE_PX, tint, (c) => {
          c.scale(TINT_RASTER, TINT_RASTER);
          paintEntityVector(c, entity.typeName);
        });
  ctx.save();
  ctx.translate(sx, sy - bob);
  ctx.rotate(spriteAngle(entity.rotation));
  ctx.scale(scale, scale);
  if (vector !== null) {
    ctx.drawImage(vector, -32, -32, 64, 64);
  } else {
    ctx.translate(-32, -32);
    paintEntityVector(ctx, entity.typeName);
  }
  ctx.restore();
}

/* ---------- 建筑 ---------- */

/** 建筑类型 → 填充色（textures-draft/buildings 配色近似） */
const BUILDING_COLORS: Record<string, { fill: string; edge: string; abbr: string }> = {
  "oc.testplugin.building.iron-mine": { fill: "#6a5a4a", edge: "#8a6a3c", abbr: "IM" },
  "oc.testplugin.building.smelter": { fill: "#5a4a44", edge: "#ff7a29", abbr: "SM" },
  "oc.engine.building.warehouse": { fill: "#8a6d4f", edge: "#a89878", abbr: "WH" },
  "oc.testplugin.building.arsenal": { fill: "#3f4650", edge: "#e8c14a", abbr: "AR" },
  "oc.testplugin.building.turret-post": { fill: "#55606a", edge: "#8a8a80", abbr: "TP" },
};

const BUILDING_DEFAULT = { fill: "#4a4a52", edge: "#70707c", abbr: "??" };

/** 矢量建筑回退（坐标以 sx,sy 为左上角，占地像素 w×h） */
function paintBuildingVector(
  ctx: CanvasRenderingContext2D,
  building: GameBuilding,
  sx: number,
  sy: number,
  tileSize: number,
): void {
  const w = building.width * tileSize;
  const h = building.height * tileSize;
  const style = BUILDING_COLORS[building.typeName] ?? BUILDING_DEFAULT;
  ctx.fillStyle = style.fill;
  ctx.fillRect(sx, sy, w, h);
  ctx.strokeStyle = style.edge;
  ctx.lineWidth = Math.max(1, tileSize * 0.08);
  ctx.strokeRect(sx + 1, sy + 1, w - 2, h - 2);
  // 名字缩写（渲染字体，随缩放）
  const fontSize = Math.max(8, Math.min(14, tileSize * 0.7));
  if (w > fontSize * 2.5 && h > fontSize * 1.5) {
    ctx.fillStyle = "rgba(255,255,255,0.82)";
    ctx.font = `${fontSize}px "JetBrains Mono", monospace`;
    ctx.textAlign = "center";
    ctx.textBaseline = "middle";
    ctx.fillText(style.abbr, sx + w / 2, sy + h / 2);
  }
}

export function drawBuilding(
  ctx: CanvasRenderingContext2D,
  building: GameBuilding,
  sx: number,
  sy: number,
  tileSize: number,
  selectedAccent: string | null,
  tint: string | null = null,
): void {
  const w = building.width * tileSize;
  const h = building.height * tileSize;
  // 服务端下发贴图路径：按建筑占地（瓦数 × tileSize）整铺贴图（配色/缩写由贴图自带），
  // 选中描边保留；未就绪/失败/字段缺席走下方矢量建筑回退。
  const textureUrl = capsOfType(building.typeName).textureUrl;
  if (textureUrl !== undefined) {
    const texture = loadTexture(resolveTextureUrl(textureUrl));
    if (texture !== null) {
      const sprite =
        tint === null
          ? texture
          : tintedSprite(
              `building-tex:${textureUrl}`,
              TINT_SPRITE_PX,
              TINT_SPRITE_PX,
              tint,
              (c) => {
                c.scale(TINT_RASTER, TINT_RASTER);
                c.drawImage(texture, 0, 0, 64, 64);
              },
            );
      ctx.drawImage(sprite, sx, sy, w, h);
      if (selectedAccent !== null) {
        ctx.strokeStyle = selectedAccent;
        ctx.lineWidth = 2;
        ctx.strokeRect(sx - 2, sy - 2, w + 4, h + 4);
      }
      return;
    }
  }
  if (tint === null) {
    paintBuildingVector(ctx, building, sx, sy, tileSize);
  } else {
    // 矢量回退按占地像素尺寸缓存（随缩放变化，LRU 上限兜底）；画到 0,0 再整块贴回 sx,sy
    const cw = Math.max(1, Math.ceil(w));
    const ch = Math.max(1, Math.ceil(h));
    const sprite = tintedSprite(
      `building-vec:${building.typeName}:${cw}x${ch}:${tileSize.toFixed(2)}`,
      cw,
      ch,
      tint,
      (c) => paintBuildingVector(c, building, 0, 0, tileSize),
    );
    ctx.drawImage(sprite, sx, sy, cw, ch);
  }
  if (selectedAccent !== null) {
    ctx.strokeStyle = selectedAccent;
    ctx.lineWidth = 2;
    ctx.strokeRect(sx - 2, sy - 2, w + 4, h + 4);
  }
}

/* ---------- 选中圈与订单路径 ---------- */

export function drawSelectionRing(
  ctx: CanvasRenderingContext2D,
  sx: number,
  sy: number,
  radiusPx: number,
  accent: string,
): void {
  ctx.strokeStyle = accent;
  ctx.lineWidth = 2;
  ctx.beginPath();
  ctx.arc(sx, sy, radiusPx, 0, Math.PI * 2);
  ctx.stroke();
}
