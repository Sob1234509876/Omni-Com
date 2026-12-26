import { resolveHttpPath } from "../api/client";

/**
 * 服务端下发贴图加载：registry 条目可选携带 textureUrl / iconUrl（相对路径，如
 * /public/oc/texture?kind=entity&name=player），先经请求层 resolveHttpPath 解析成完整
 * URL（baseUrl 空时走同源 /oc-api 代理），再由 loadTexture 用 new Image() 加载
 * （SVG 浏览器原生可画）。模块级缓存按完整 URL 记状态，同一贴图只发起一次加载：
 * - 已加载：后续调用同步返回同一 HTMLImageElement（drawImage 前再校验解码状态）；
 * - 加载中：返回 null，调用方本帧跳过贴图走矢量回退，下一帧再试；
 * - 失败（404 / 跨域拦截 / 解码错误）：标记 failed 永久走回退，不再重试。
 */

interface TextureRecord {
  image: HTMLImageElement;
  phase: "loading" | "loaded" | "failed";
}

const TEXTURES = new Map<string, TextureRecord>();

/** registry 相对路径 → 请求层解析的完整 URL（缓存的键） */
export function resolveTextureUrl(path: string): string {
  return resolveHttpPath(path);
}

/**
 * 取贴图：已就绪返回 Image 元素；未就绪（首次调用发起加载 / 加载中 / 解码数据
 * 不可用）返回 null，调用方本帧走矢量回退。失败标记后恒 null（不再重试）。
 */
export function loadTexture(url: string): HTMLImageElement | null {
  const cached = TEXTURES.get(url);
  if (cached !== undefined) {
    // drawImage 前置校验：complete / naturalWidth 不满足（SVG 无固有尺寸等）按未就绪回退
    return cached.phase === "loaded" && cached.image.complete && cached.image.naturalWidth > 0
      ? cached.image
      : null;
  }
  const record: TextureRecord = { image: new Image(), phase: "loading" };
  TEXTURES.set(url, record);
  record.image.onload = () => {
    record.phase = "loaded";
  };
  record.image.onerror = () => {
    // 404 / 跨域拦截 / 解码失败 → 永久回退矢量精灵，不再重试
    record.phase = "failed";
  };
  record.image.src = url;
  return null;
}

/** 该 URL 的贴图是否已永久失败（404/解码错误等，onerror 已触发，不会再变就绪） */
export function textureFailed(url: string): boolean {
  const cached = TEXTURES.get(url);
  return cached !== undefined && cached.phase === "failed";
}

/** 登出清理（随 registry.reset 一起调用；下次进入世界重新加载） */
export function reset(): void {
  TEXTURES.clear();
}
