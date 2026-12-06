import type { ClientPlugin, UserCenterApi } from "./types";
import osaPlugin from "../plugins/osa";
import oscPlugin from "../plugins/osc";
import ocPlugin from "../plugins/oc";
import shellIcon from "../assets/icon/oc.png";

export const SHELL_TITLE = "Omni Com";
export const SHELL_ICON = shellIcon;

/** 插件注册表：新插件在数组里加一项即接入导航栏与路由 */
export const plugins: ClientPlugin[] = [
  osaPlugin,
  oscPlugin,
  ocPlugin, // 临时调试插件：接入 oc-server，正式测试插件待设计（届时移除）
];

/** 用户中心默认取注册表中第一个提供 userCenter 的插件（当前即 OSA） */
export function getShellUserCenter(): UserCenterApi | null {
  return plugins.find((plugin) => plugin.userCenter !== undefined)?.userCenter ?? null;
}
