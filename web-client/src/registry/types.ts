import type { RouteRecordRaw, Router } from "vue-router";

/**
 * 导航栏条目：labelKey 为 i18n 键；visible/badge 在渲染期调用，闭包读 store 即保持响应性。
 * icon 为 Font Awesome 类名（如 "fa-solid fa-comments"），side 子面板内展示。
 */
export interface PluginNavItem {
  labelKey: string;
  path: string;
  /** Font Awesome 类名（如 "fa-solid fa-user"），缺省时不渲染图标 */
  icon?: string;
  visible: () => boolean;
  /** 徽标计数（如未处理请求数），≥1 时显示 */
  badge?: () => number;
}

/** 分组条目：同组按钮渲染在同一个 caption 之下（labelKey 为 i18n 键） */
export interface PluginNavGroup {
  labelKey: string;
  items: PluginNavItem[];
}

/** 用户中心 API：壳层（TopNav）消费注册表中第一个提供此实现的插件 */
export interface UserCenterApi {
  /** 用户中心相关页面路径（登录 / 注册 / 个人中心 / 登出 / 注销账号；后两项可选） */
  pages: {
    login: string;
    register: string;
    me: string;
    logout: string;
    deleteAccount: string;
    /** 可选：安全设置页（登录菜单里有值才渲染入口） */
    security?: string;
    /** 可选：个人信息页（登录菜单里有值才渲染入口） */
    details?: string;
  };
  /** 登录态（闭包读 store 保持响应性） */
  isLoggedIn: () => boolean;
  /** 头像地址；未登录或无法确定用户时返回 null（壳层用 fa-user 占位） */
  avatarUrl: () => string | null;
  /** 可选：会话存在但资料未加载时拉取资料（刷新页面后恢复头像用） */
  refresh?: () => Promise<void>;
}

/** 设置项控件类型：string 文本框 / boolean 勾选框 / enum 下拉框 */
export type PluginSettingType = "string" | "boolean" | "enum";

/** enum 设置的单个选项：value 为存储值，labelKey 为选项文案的 i18n 键 */
export interface PluginSettingChoice {
  value: string;
  labelKey: string;
}

/**
 * 设置页条目定义：key 即 localStorage 存储键（插件自读自写），labelKey 为 i18n 键。
 * type 缺省按 "string" 处理（兼容老声明，如 OSA 的 baseUrl）；
 * 壳层与新声明都应显式写 type。boolean 以 "true"/"false" 字符串存储。
 */
export interface PluginSettingDef {
  key: string;
  labelKey: string;
  /** 控件类型；缺省 "string" */
  type?: PluginSettingType;
  /** enum 专用：下拉选项 */
  choices?: PluginSettingChoice[];
  /** 未保存时的默认值（settingsStore.get 的回退值）；缺省空串 */
  default?: string;
  /** string 文本框占位文案 */
  placeholder?: string;
}

/**
 * 客户端插件注册协议：每个插件一个独立目录，导出一份本接口的实现，
 * 在 registry/plugins.ts 的 plugins 数组里登记一项即完成接入，壳零改动。
 */
export interface ClientPlugin {
  id: string;
  /** 组标题（nav 多于一项时显示），也作插件标识 */
  name: string;
  /** 插件入口路径 */
  home: string;
  /** 插件自己的全部路由，path 建议以 /<id> 开头避免冲突 */
  routes: RouteRecordRaw[];
  /** 导航栏条目；缺省时不渲染（测试期兼容用，正式插件都应提供） */
  nav?: PluginNavItem[];
  /** side 导航分组（渲染在插件常规条目之后的成组条目） */
  navGroups?: PluginNavGroup[];
  /** side 导航轨道图标（fa 类名）；缺省时取首个带 icon 的 nav 条目 */
  icon?: string;
  /** side 导航条目插入方向：top（默认，自上而下）或 bottom（设置入口上方） */
  sideSlot?: "top" | "bottom";
  /** 用户中心实现；壳层取注册表中第一个提供的插件 */
  userCenter?: UserCenterApi;
  /** 设置页条目；声明后壳层设置页按插件分节渲染，保存时统一写回 localStorage */
  settings?: PluginSettingDef[];
  /** 注册期回调：装路由守卫、请求层依赖注入等（此刻 pinia 已装、尚未挂载） */
  setup?: (router: Router) => void;
}
