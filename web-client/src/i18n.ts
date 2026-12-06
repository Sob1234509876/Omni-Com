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
          placeholder: "设置页占位：内容与样式后续研究。",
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
          placeholder: "Settings placeholder: content and styling to be designed later.",
        },
      },
    },
  },
});
