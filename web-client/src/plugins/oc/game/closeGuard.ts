import { i18n } from "../../../i18n";
import { showInfo } from "../errors";

/**
 * 世界页的误关保护：Ctrl+W（以及 Mac 上的 Cmd+W）不再直接关掉标签页。
 *
 * 浏览器对 Ctrl+W 的拦截能力不一：keydown 里 preventDefault 只能让一部分浏览器听劝（Firefox
 * 会拦截，Chrome 仍然会关），所以这里同时挂了一个 beforeunload —— 浏览器会弹出「离开此网站？」
 * 确认框，这是 Chrome 下唯一可靠的兜底。两者只在世界页处于激活状态时生效（KeepAlive 离页即
 * 解除），别的页面不受影响；离页时由浏览器正常放行（例如登出时跳转走不弹框）。
 */

let installed = false;

function onKeyDown(event: KeyboardEvent): void {
  if (!(event.ctrlKey || event.metaKey) || event.altKey || event.shiftKey) return;
  if (event.key !== "w" && event.key !== "W") return;
  event.preventDefault();
  event.stopPropagation();
  showInfo(i18n.global.t("oc.game.guard.ctrlW"));
}

function onBeforeUnload(event: BeforeUnloadEvent): void {
  event.preventDefault();
  // Chrome 需要 returnValue 非空才会弹确认框（历史行为，现代浏览器仍兼容）。
  event.returnValue = "";
}

/** 进入世界页：启用误关保护（重复调用安全） */
export function startCloseGuard(): void {
  if (installed) return;
  installed = true;
  window.addEventListener("keydown", onKeyDown, true);
  window.addEventListener("beforeunload", onBeforeUnload);
}

/** 离开世界页：解除误关保护（重复调用安全） */
export function stopCloseGuard(): void {
  if (!installed) return;
  installed = false;
  window.removeEventListener("keydown", onKeyDown, true);
  window.removeEventListener("beforeunload", onBeforeUnload);
}
