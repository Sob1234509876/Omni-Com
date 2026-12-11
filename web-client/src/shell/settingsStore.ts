import { defineStore } from "pinia";
import { allSettingsSections, THEME_SETTING_KEY } from "../registry/settings";
import type { PluginSettingDef } from "../registry/types";

/** 主题名：与 registry/settings.ts 中 oc.settings.theme 的 choices 一一对应 */
export type ThemeName = "omni" | "dark" | "light";

/** 全量设置项的 defs（摊平）：查默认值与启动快照的键集合用 */
const allDefs: PluginSettingDef[] = allSettingsSections().flatMap(
  (section) => section.defs,
);

/** key → 声明的默认值；未声明 default 的键不在表内（get 再回退空串） */
const defaults: Record<string, string> = {};
for (const def of allDefs) {
  if (def.default !== undefined) {
    defaults[def.key] = def.default;
  }
}

/** 启动快照：从 localStorage 全量读取已保存的设置键（只读已知键，不夹带无关数据） */
function readSaved(): Record<string, string> {
  const saved: Record<string, string> = {};
  for (const def of allDefs) {
    const value = localStorage.getItem(def.key);
    if (value !== null) {
      saved[def.key] = value;
    }
  }
  return saved;
}

/** 取值共用逻辑：已保存值优先，其次声明的 default，最后空串（空 = 未设置） */
function resolveValue(state: { saved: Record<string, string> }, key: string): string {
  return state.saved[key] ?? defaults[key] ?? "";
}

/**
 * 壳层设置 store：设置页与主题应用的数据源。
 * localStorage 仍是唯一持久层（插件自读自写的约定不变），本 store 只维护一份
 * 已保存值的响应式快照；保存走 setRaw 全量写回后刷新快照。
 */
export const useSettingsStore = defineStore("shell-settings", {
  state: () => ({
    /** 已保存值快照（localStorage 中存在才记录；未保存的键取值走 default 回退） */
    saved: readSaved(),
  }),
  getters: {
    /** 读取设置值：未保存回声明的 default，再缺省空串（与插件 store 的空值约定一致） */
    get(state) {
      return (key: string): string => resolveValue(state, key);
    },
    /** 读取 boolean 设置（以 "true"/"false" 字符串存储，见 registry/types.ts） */
    getBool(state) {
      return (key: string): boolean => resolveValue(state, key) === "true";
    },
    /** 当前主题：localStorage 被手改成非法值时回退 omni（omni 即 :root 默认配色） */
    theme(state): ThemeName {
      const value = resolveValue(state, THEME_SETTING_KEY);
      return value === "dark" || value === "light" ? value : "omni";
    },
  },
  actions: {
    /**
     * 全量写回：逐项落 localStorage（空值 removeItem，与 osa/osc/oc store 的
     * base-url 约定一致）后刷新快照。map 的键应来自设置节 defs。
     */
    setRaw(map: Record<string, string>) {
      for (const [key, value] of Object.entries(map)) {
        if (value === "") {
          localStorage.removeItem(key);
        } else {
          localStorage.setItem(key, value);
        }
      }
      this.saved = readSaved();
    },
  },
});
