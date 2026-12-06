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
          saved: "设置已保存",
          /* baseUrl 在插件 store 创建时快照，直接写 localStorage 需刷新才生效 */
          refreshHint: "刷新页面后生效",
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
          saved: "Settings saved",
          refreshHint: "Reload the page to apply changes",
        },
      },
    },
  },
});
