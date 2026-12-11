import { createI18n } from "vue-i18n";

/** zh 前缀（zh-CN/zh-TW/zh-HK/zh-SG…）全归 zh-CN，其余归 en-US */
function detectLocale(): string {
  const language = navigator.language ?? "";
  return language.toLowerCase().startsWith("zh") ? "zh-CN" : "en-US";
}

export const i18n = createI18n({
  legacy: false,
  locale: detectLocale(),
  fallbackLocale: "en-US",
  messages: {
    "zh-CN": {
      shell: {
        dialog: {
          confirm: "确认",
          cancel: "取消",
        },
        nav: {
          settings: "设置",
        },
        settings: {
          save: "保存设置",
          restore: "恢复当前设置",
          saved: "设置已保存",
          /* 主题经 settingsStore 即时生效；baseUrl 在插件 store 创建时快照，需刷新才生效 */
          refreshHint: "主题已即时生效，服务器地址刷新页面后生效",
          /* 顶行按钮旁的未保存更改提示（dirty 时显示） */
          dirtyHint: "有未保存的更改",
          section: {
            shell: "通用",
          },
          theme: {
            label: "主题",
            omni: "Omni（暗紫）",
            dark: "深色",
            light: "浅色",
          },
        },
      },
    },
    "en-US": {
      shell: {
        dialog: {
          confirm: "Confirm",
          cancel: "Cancel",
        },
        nav: {
          settings: "Settings",
        },
        settings: {
          save: "Save settings",
          restore: "Revert to saved",
          saved: "Settings saved",
          /* Theme applies instantly via settingsStore; baseUrls need a page reload */
          refreshHint: "Theme applied now; server addresses take effect after reload",
          /* Unsaved-changes hint next to the header buttons (shown while dirty) */
          dirtyHint: "Unsaved changes",
          section: {
            shell: "General",
          },
          theme: {
            label: "Theme",
            omni: "Omni (dark purple)",
            dark: "Dark",
            light: "Light",
          },
        },
      },
    },
  },
});
