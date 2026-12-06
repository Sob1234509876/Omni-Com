import type { ClientPlugin } from "../../registry/types";
import { i18n } from "../../i18n";
import { configureBaseUrlAccessor, configureJwtAccessor } from "./api/client";
import { ocMessages } from "./locales";
import { useOcSessionStore } from "./stores/session";

for (const [locale, messages] of Object.entries(ocMessages)) {
  i18n.global.mergeLocaleMessage(locale, { oc: messages });
}

/**
 * OC 游戏插件：接入 oc-server（:8082，经 /oc-api 代理），/oc/world 为 Canvas
 * 实时游戏视图（世界渲染 / 命令 / 订单 / 调试浮层）。
 * 身份复用 OSA 登录态（osa.jwt），oc-server 用 OSA JWKS 验签、按 sub 懒创建玩家。
 */
const plugin: ClientPlugin = {
  id: "oc",
  name: "Omni Com",
  home: "/oc/world",
  icon: "fa-solid fa-chess-rook",
  routes: [
    {
      path: "/oc/world",
      component: () => import("./pages/WorldPage.vue"),
      meta: { requiresAuth: true },
    },
  ],
  settings: [{ key: "oc.base-url", labelKey: "oc.settings.server-address" }],
  nav: [
    {
      labelKey: "oc.nav.world",
      path: "/oc/world",
      icon: "fa-solid fa-chess-rook",
      visible: () => useOcSessionStore().isLoggedIn,
    },
  ],
  setup(router) {
    // private 请求自动带 Bearer：请求时刻才读 store（pinia 届时已激活）
    configureJwtAccessor(() => useOcSessionStore().jwt);
    configureBaseUrlAccessor(() => useOcSessionStore().baseUrl);
    // 自带 requiresAuth 守卫（与 osa 的全局守卫同款语义，插件自身可独立成立）
    router.beforeEach((to) => {
      if (to.meta.requiresAuth === true && !useOcSessionStore().isLoggedIn) {
        return "/osa/login";
      }
    });
  },
};

export default plugin;
