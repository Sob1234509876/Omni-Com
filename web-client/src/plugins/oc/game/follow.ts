import { ref } from "vue";
import { gameCamera } from "./camera";
import * as interp from "./interp";
import { currentDimensionId, entities } from "./state";

/**
 * 视角跟随（镜头锁在某个单位身上）：
 * - followId 指向当前跟随的实体；只跟实体（不跟建筑/传送门），被跟随单位每帧的显示位置
 *   （interp.displayOf，已做 100ms 关键帧插值）就是镜头中心，所以单位始终在屏幕正中、
 *   移动时镜头平滑跟过去；
 * - 入口：选中面板里该单位条目的「跟随」按钮，或按 F（跟随当前选中的第一个实体；再按一次
 *   取消/切换到新选中的单位；没有选中且正在跟随时按 F 直接取消）；
 * - 取消：手动平移视角（WASD/方向键/贴边滚动）、雷达点击传送、玩家定位、旅行地图的
 *   「视野移动到此处」/路标跳转都会调 stopFollow()；缩放不取消（被跟随单位保持在中心）；
 * - 打开旅行地图时 pauseFollow() 暂停（在地图里看别处时镜头别继续跑），关闭地图
 *   resumeFollow() 恢复；
 * - 目标死亡/被移除/换维度：updateFollow 下一帧发现实体不在当前维度就自动取消；
 * - 跟随不持久化；离开世界页时 FollowBadge 卸载会 stopFollow + resumeFollow 收尾。
 */
export const followId = ref<number | null>(null);

/** 旅行地图打开期间暂停跟随；地图关掉后恢复 */
let paused = false;

function centerOn(id: number): void {
  const entity = entities.get(id);
  if (entity === undefined) return;
  const position = interp.displayOf(id) ?? { x: entity.x, y: entity.y };
  gameCamera.teleportTo(position.x, position.y);
}

/** 开始跟随某实体；实体不存在或不在当前维度时返回 false、不改变状态 */
export function startFollow(id: number): boolean {
  const entity = entities.get(id);
  if (entity === undefined || entity.dimensionId !== currentDimensionId.value) return false;
  followId.value = id;
  centerOn(id);
  return true;
}

/** 停止跟随（镜头留在原地） */
export function stopFollow(): void {
  followId.value = null;
}

/** 切换：正在跟这个单位就取消，否则开始跟它 */
export function toggleFollow(id: number): void {
  if (followId.value === id) stopFollow();
  else startFollow(id);
}

export function pauseFollow(): void {
  paused = true;
}

export function resumeFollow(): void {
  paused = false;
  if (followId.value !== null) centerOn(followId.value);
}

/**
 * 渲染循环每帧调用（实体插值 tick 之后、区块视野保障之前）：把镜头中心贴到被跟随单位的
 * 显示位置；暂停时不动；目标没了/换维度就自动停止。
 */
export function updateFollow(): void {
  const id = followId.value;
  if (id === null) return;
  const entity = entities.get(id);
  if (entity === undefined || entity.dimensionId !== currentDimensionId.value) {
    stopFollow();
    return;
  }
  if (paused) return;
  centerOn(id);
}
