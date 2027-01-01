/**
 * 关系色叠染（#12）：把原精灵先画进离屏 canvas，再用 `source-atop` 在最上层叠一层关系色。
 * - `source-atop` 只覆盖已有像素：贴图的透明区域、轮廓外的空地不会被染色，形状/明暗/描边
 *   细节仍保留，只是整体色相偏向关系色（非我方单位/建筑默认渲染用这个）；
 * - 关系色是纯色 + 半透明混合，发光/高光/阴影依旧可辨；我方不调用本模块（保持原贴图）；
 * - 结果按「绘制源 + 关系色」缓存（Map 即 LRU，上限 MAX_CACHED），每帧只做一次 drawImage，
 *   不因缩放、旋转或帧动画重建；缓存键由调用方给出（贴图 URL / 类型名 / 建筑像素尺寸）。
 */
export const TEAM_TINT_ALPHA = 0.55;

/** 离屏精灵缓存上限：类型 × 关系色 × 少量缩放档，正常远低于此值 */
const MAX_CACHED = 192;
const cache = new Map<string, HTMLCanvasElement>();

/**
 * 取（或生成）一张叠染后的离屏精灵。
 * @param key 绘制源标识（贴图 URL 或类型名等，调用方保证同 key 同画面）
 * @param width/height 离屏像素尺寸（顶点坐标原点在左上角）
 * @param color 关系色（SIDE_COLORS 之一）
 * @param draw 在 0,0 起的局部坐标系里画原精灵（可多次绘制/矢量路径）
 */
export function tintedSprite(
  key: string,
  width: number,
  height: number,
  color: string,
  draw: (ctx: CanvasRenderingContext2D) => void,
): HTMLCanvasElement {
  const cacheKey = `${key}|${color}`;
  const cached = cache.get(cacheKey);
  if (cached !== undefined) {
    // 命中移到队尾（LRU：超出上限时从队首淘汰）
    cache.delete(cacheKey);
    cache.set(cacheKey, cached);
    return cached;
  }

  const canvas = document.createElement("canvas");
  canvas.width = Math.max(1, Math.ceil(width));
  canvas.height = Math.max(1, Math.ceil(height));
  const ctx = canvas.getContext("2d");
  if (ctx === null) return canvas; // 理论上不会发生：返回空画布也不至于崩溃
  draw(ctx);
  ctx.globalCompositeOperation = "source-atop";
  ctx.globalAlpha = TEAM_TINT_ALPHA;
  ctx.fillStyle = color;
  ctx.fillRect(0, 0, canvas.width, canvas.height);
  ctx.globalCompositeOperation = "source-over";
  ctx.globalAlpha = 1;

  cache.set(cacheKey, canvas);
  if (cache.size > MAX_CACHED) {
    const oldest = cache.keys().next().value;
    if (oldest !== undefined) cache.delete(oldest);
  }
  return canvas;
}
