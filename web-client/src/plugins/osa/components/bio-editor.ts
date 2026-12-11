import { computed } from "vue";
import type { ComputedRef } from "vue";
import { useI18n } from "vue-i18n";
import { config } from "md-editor-v3";
import type { MdHeadingId, Themes } from "md-editor-v3";
import { useSettingsStore } from "../../../shell/settingsStore";
import "./bio-editor.css";

/** 第三方静态资源的本地地址（vendor/ 下是 vite-plugin-static-copy 在 dev / build 期复制出的副本） */
function vendorUrl(path: string): string {
  /* 前缀取 BASE_URL：vite.config.ts 的 base 是 "./"，构建后得到相对入口文档的
     "./vendor/…"，站点被挂到子路径（如 /osa/）下伺服时也能解析到 */
  return `${import.meta.env.BASE_URL}vendor/${path}`;
}

/**
 * md-editor-v3 的运行期扩展资源默认从 CDN（unpkg）动态加载，大陆网络不可靠：
 * 这里改指本地副本，展示（MdPreview）与编辑器（MdEditor）共用这一份全局配置。
 * 复制规则见 vite.config.ts；mermaid / echarts 体积大且极少用到，仍走库默认的 CDN。
 */
config({
  editorExtensions: {
    highlight: {
      js: vendorUrl("highlightjs/highlight.min.js"),
      /* 代码高亮配色按 light / dark 各备一套，跟随编辑器的 theme 切换（只覆盖用到的 atom 这一套） */
      css: {
        atom: {
          light: vendorUrl("highlightjs/styles/atom-one-light.min.css"),
          dark: vendorUrl("highlightjs/styles/atom-one-dark.min.css"),
        },
      },
    },
    katex: {
      js: vendorUrl("katex/katex.min.js"),
      css: vendorUrl("katex/katex.min.css"),
    },
    prettier: {
      standaloneJs: vendorUrl("prettier/standalone.js"),
      parserMarkdownJs: vendorUrl("prettier/plugins/markdown.js"),
    },
    screenfull: {
      js: vendorUrl("screenfull/screenfull.js"),
    },
  },
  /* 库传给 KaTeX 的默认值保留（throwOnError / trust:false 等），只把坏公式的提示色接到主题上 */
  katexConfig: (base) => ({ ...base, errorColor: "var(--oc-danger-text)" }),
  /* echarts 画在 canvas 上、不吃 CSS 变量：暗色主题下库套的是 echarts 自带的 dark 主题，
     底色是写死的深蓝，会从卡片里突兀地凸出来。改成透明让它融进卡片底色，
     文字 / 线条配色仍跟随库的 light / dark */
  echartsConfig: (base) => ({ ...base, backgroundColor: "transparent" }),
});

/**
 * 编辑器主题：壳层三套主题归并成库的两套——light → light，dark / omni 都是暗色系 → dark。
 * 细部颜色不靠它，而是 bio-editor.css 把库的 --md-* 变量接到 --oc-* 令牌上。
 */
export function useMdTheme(): ComputedRef<Themes> {
  const settings = useSettingsStore();
  return computed(() => (settings.theme === "light" ? "light" : "dark"));
}

/** 编辑器内置语言只有 zh-CN / en-US：跟随 vue-i18n 当前 locale，中文系一律用 zh-CN */
export function useMdLanguage(): ComputedRef<"zh-CN" | "en-US"> {
  const { locale } = useI18n();
  return computed(() =>
    locale.value.toLowerCase().startsWith("zh") ? "zh-CN" : "en-US",
  );
}

/**
 * 标题 id 按序号固定生成，不回显标题原文：库靠固定 id（如 md-editor-katex）查找自己插入的
 * script / link，用户写的介绍不该能在页面里造出同名元素去干扰它。
 * prefix 用来区分同页并存的多个实例（资料页展示区 / 编辑器预览区）。
 */
export function mdHeadingId(prefix: string): MdHeadingId {
  return ({ index }): string => `${prefix}-heading-${index}`;
}

const MERMAID_FENCE = /(^|\n)[ \t]{0,3}(`{3,}|~{3,})[ \t]*mermaid[ \t]*(?=\r?\n|$)/;
const ECHARTS_FENCE = /(^|\n)[ \t]{0,3}(`{3,}|~{3,})[ \t]*echarts[ \t]*(?=\r?\n|$)/;

/** 正文是否写了 mermaid 围栏代码块（``` 或 ~~~ 开围栏，行首最多缩进 3 格） */
export function hasMermaidBlock(text: string): boolean {
  return MERMAID_FENCE.test(text);
}

/** 正文是否写了 echarts 围栏代码块 */
export function hasEchartsBlock(text: string): boolean {
  return ECHARTS_FENCE.test(text);
}
