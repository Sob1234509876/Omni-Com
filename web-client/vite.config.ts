import { fileURLToPath } from "node:url";
import vue from "@vitejs/plugin-vue";
import { defineConfig, normalizePath } from "vite";
import { viteStaticCopy } from "vite-plugin-static-copy";
import type { Target } from "vite-plugin-static-copy";

const API_TARGET = "http://localhost:8080";
/* 单进程开发流（默认）：OSC 也并入合一进程（@EnableOscServer，:8080），/osc-api 与
   OC 同款指向它。若回到独立 OSC 流（osc-server bootJar 监听 :8081），把下一行
   端口改回 8081 即可，其余配置不动。 */
const OSC_TARGET = "http://localhost:8080";
/* 单进程开发流（默认）：/oc-api 指向 :projects:oc:oc-plugin-test:run 启动的合一进程
   （OSA + OC 共享一个 ApplicationContext，同端口 :8080）。若回到两进程流（独立
   oc-server bootRun 监听 :8082），把下一行端口改回 8082 即可，其余配置不动。 */
const OC_TARGET = "http://localhost:8080";

/** node_modules 内某个文件的绝对路径（统一成正斜杠：static-copy 的 glob 在 Windows 上也要它） */
function npmFile(relative: string): string {
  return normalizePath(
    fileURLToPath(new URL(`node_modules/${relative}`, import.meta.url)),
  );
}

/** 把包里的若干文件平铺复制到 vendor/<name>/ 下 */
function vendorFiles(name: string, files: Array<string>): Target {
  return {
    src: files.map(npmFile),
    dest: `vendor/${name}`,
    rename: { stripBase: true },
  };
}

/**
 * md-editor-v3 在运行期动态加载的第三方资源（KaTeX、代码高亮、prettier、screenfull）。
 * 库默认从 CDN（unpkg）取，大陆网络不可靠：这里在 dev / build 期把各 npm 包里的文件原样
 * 复制到 vendor/ 下，再由 src/plugins/osa/components/bio-editor.ts 把库配置指向这些本地副本。
 * 产物只进 dist（dev 由插件直接伺服源文件），不进仓库。
 */
const vendorAssets = viteStaticCopy({
  targets: [
    vendorFiles("katex", ["katex/dist/katex.min.js", "katex/dist/katex.min.css"]),
    {
      /* KaTeX 样式表按相对路径 fonts/… 找字体，字体目录结构要原样保留 */
      src: `${npmFile("katex/dist/fonts")}/*`,
      dest: "vendor/katex/fonts",
      rename: { stripBase: true },
    },
    vendorFiles("highlightjs", ["@highlightjs/cdn-assets/highlight.min.js"]),
    vendorFiles("highlightjs/styles", [
      "@highlightjs/cdn-assets/styles/atom-one-light.min.css",
      "@highlightjs/cdn-assets/styles/atom-one-dark.min.css",
    ]),
    vendorFiles("prettier", ["prettier/standalone.js"]),
    vendorFiles("prettier/plugins", ["prettier/plugins/markdown.js"]),
    vendorFiles("screenfull", ["screenfull/dist/screenfull.js"]),
  ],
});

export default defineConfig({
  /* 相对资源路径：dist 可被 OSA 挂到任意子路径伺服（如 /osa/**），不绑死站点根；
     注意 file:// 双击仍不可用（ES module 被 Chrome 禁），看构建产物请走 npm run preview */
  base: "./",
  plugins: [vue(), vendorAssets],
  server: {
    /* 开发期把 OSA API 四个前缀代理到本机 osa-server：
       服务端 CORS 未 expose 自定义 description 响应头，跨域时 JS 读不到错误文案，
       同源代理让页面以同源视角调用（部署基线同样要求与 API 同源）。 */
    proxy: {
      "/anonymous": { target: API_TARGET, changeOrigin: true },
      "/public": { target: API_TARGET, changeOrigin: true },
      "/private": { target: API_TARGET, changeOrigin: true },
      "/.well-known": { target: API_TARGET, changeOrigin: true },
      /* OSC（:8081）与 OSA 共用 /private /public 前缀，改走 /osc-api 前缀 + 去前缀重写；
         ws:true 让 event-bus 的 WebSocket 升级请求也走代理 */
      "/osc-api": {
        target: OSC_TARGET,
        changeOrigin: true,
        ws: true,
        rewrite: (path) => path.replace(/^\/osc-api/, ""),
      },
      /* OC 游戏服务器（单进程开发流下与 OSA 同进程同端口，见上方 OC_TARGET 注释），
         同款去前缀代理；ws:true 让 event-bus 的 WebSocket 升级请求也走代理
         （临时调试插件用，正式测试插件待设计） */
      "/oc-api": {
        target: OC_TARGET,
        changeOrigin: true,
        ws: true,
        rewrite: (path) => path.replace(/^\/oc-api/, ""),
      },
    },
  },
});
