import { plugins } from "./plugins";
import type { PluginSettingDef } from "./types";

/** 壳层设置节标识（SettingsSection.ownerKey），区别于各插件节的插件 id */
export const SHELL_SETTINGS_ID = "shell";

/** 壳层设置节名的 i18n 键 */
export const SHELL_SETTINGS_TITLE_KEY = "shell.settings.section.shell";

/** 主题设置的 localStorage 键（settingsStore 消费并应用到 documentElement） */
export const THEME_SETTING_KEY = "oc.settings.theme";

/** 壳层自己的设置项：主题三选一，default = omni（= 现状暗紫调配色） */
export const shellSettingDefs: PluginSettingDef[] = [
  {
    key: THEME_SETTING_KEY,
    labelKey: "shell.settings.theme.label",
    type: "enum",
    choices: [
      { value: "omni", labelKey: "shell.settings.theme.omni" },
      { value: "dark", labelKey: "shell.settings.theme.dark" },
      { value: "light", labelKey: "shell.settings.theme.light" },
    ],
    default: "omni",
  },
];

/** 设置节：ownerKey 为节标识（v-for key / 归属判断），owner 为节标题文案 */
export interface SettingsSection {
  /** 节所有者标识：壳层节 = "shell"，插件节 = 插件 id */
  ownerKey: string;
  /**
   * 节标题：壳层节为 i18n 键（渲染方需 t()），插件节为插件名（字面展示名，直接输出）；
   * 用 ownerKey === SHELL_SETTINGS_ID 区分两种取值方式。
   */
  owner: string;
  defs: PluginSettingDef[];
}

/**
 * 全量设置节：壳层节固定在最前，之后按 plugins 注册顺序追加声明了 settings 的插件节。
 * 设置页渲染与 settingsStore 的键集合都以此为准。
 */
export function allSettingsSections(): SettingsSection[] {
  const sections: SettingsSection[] = [
    { ownerKey: SHELL_SETTINGS_ID, owner: SHELL_SETTINGS_TITLE_KEY, defs: shellSettingDefs },
  ];
  for (const plugin of plugins) {
    if (plugin.settings !== undefined && plugin.settings.length > 0) {
      sections.push({ ownerKey: plugin.id, owner: plugin.name, defs: plugin.settings });
    }
  }
  return sections;
}
