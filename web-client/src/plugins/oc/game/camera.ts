import {
  BASE_TILE_PX,
  EDGE_MARGIN_PX,
  PAN_SPEED_TILES_PER_SEC,
  ZOOM_MAX,
  ZOOM_MIN,
  WHEEL_ZOOM_FACTOR,
} from "./constants";

/**
 * 相机：世界坐标（瓦片）↔ 屏幕像素。cx/cy 是视口中心的瓦片坐标，zoom 是缩放倍数
 * （tileSize = zoom × BASE_TILE_PX）。缩放以鼠标为锚点；平移由边缘滚动 + 方向键/WASD 驱动
 * （右键保留给移动命令，不做拖拽平移），teleportTo 供玩家定位按钮直跳。
 */
export class Camera {
  cx = 0;
  cy = 0;
  zoom = 1;

  /** 每瓦片当前像素数 */
  get tileSize(): number {
    return this.zoom * BASE_TILE_PX;
  }

  worldToScreenX(worldX: number, width: number): number {
    return (worldX - this.cx) * this.tileSize + width / 2;
  }

  worldToScreenY(worldY: number, height: number): number {
    return (worldY - this.cy) * this.tileSize + height / 2;
  }

  screenToWorldX(screenX: number, width: number): number {
    return (screenX - width / 2) / this.tileSize + this.cx;
  }

  screenToWorldY(screenY: number, height: number): number {
    return (screenY - height / 2) / this.tileSize + this.cy;
  }

  /** 以屏幕点为锚缩放：锚点世界坐标在缩放前后保持重合 */
  zoomAt(screenX: number, screenY: number, width: number, height: number, deltaY: number): void {
    const anchorWorldX = this.screenToWorldX(screenX, width);
    const anchorWorldY = this.screenToWorldY(screenY, height);
    const factor = Math.exp(-deltaY * WHEEL_ZOOM_FACTOR);
    this.zoom = Math.min(ZOOM_MAX, Math.max(ZOOM_MIN, this.zoom * factor));
    // 缩放后把锚点拉回原屏幕位置（相机中心反向平移）
    this.cx = anchorWorldX - (screenX - width / 2) / this.tileSize;
    this.cy = anchorWorldY - (screenY - height / 2) / this.tileSize;
  }

  /** 屏幕像素位移 → 世界坐标位移（相机跟着走） */
  panByScreen(dxPx: number, dyPx: number): void {
    this.cx += dxPx / this.tileSize;
    this.cy += dyPx / this.tileSize;
  }

  /** 方向键/贴边驱动：dx/dy ∈ {-1,0,1}，dtSec 为帧间隔，速度按 zoom 反比（视觉恒速） */
  panByInput(dx: number, dy: number, dtSec: number): void {
    const tilesPerSec = PAN_SPEED_TILES_PER_SEC / this.zoom;
    this.cx += dx * tilesPerSec * dtSec;
    this.cy += dy * tilesPerSec * dtSec;
  }

  /** 定位传送：视口中心直接跳到目标世界坐标（玩家定位按钮用，瞬时跳转不做动画） */
  teleportTo(x: number, y: number): void {
    this.cx = x;
    this.cy = y;
  }

  /**
   * 边缘滚动判定：鼠标贴视口 EDGE_MARGIN_PX 内沿该方向滚动；返回 dx/dy ∈ {-1,0,1}。
   * pointer 在视口外（比如挪到面板上）不滚动。
   */
  edgeScroll(mouseX: number, mouseY: number, width: number, height: number, inside: boolean): { dx: number; dy: number } {
    if (!inside) return { dx: 0, dy: 0 };
    let dx = 0;
    let dy = 0;
    if (mouseX >= 0 && mouseX < EDGE_MARGIN_PX) dx = -1;
    else if (mouseX <= width && mouseX > width - EDGE_MARGIN_PX) dx = 1;
    if (mouseY >= 0 && mouseY < EDGE_MARGIN_PX) dy = -1;
    else if (mouseY <= height && mouseY > height - EDGE_MARGIN_PX) dy = 1;
    return { dx, dy };
  }
}

/** 全局唯一相机（游戏页各组件/渲染循环共享） */
export const gameCamera = new Camera();
