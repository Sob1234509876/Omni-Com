import type { ClientPlugin } from "../../registry/types";
import { i18n } from "../../i18n";
import { configureBaseUrlAccessor } from "./api/client";
import { endpoints } from "./api/endpoints";
import { osaMessages } from "./locales";
import { useSessionStore } from "./stores/session";

for (const [locale, messages] of Object.entries(osaMessages)) {
  i18n.global.mergeLocaleMessage(locale, { osa: messages });
}

const plugin: ClientPlugin = {
  id: "osa",
  name: "OSA",
  home: "/osa/login",
  /* side 导航轨道图标：OSA 主功能是用户管理 */
  icon: "fa-solid fa-user",
  /* 用户中心实现：壳层 TopNav 右侧的用户中心元素默认用 OSA */
  userCenter: {
    pages: {
      login: "/osa/login",
      register: "/osa/register",
      me: "/osa/me",
      logout: "/osa/logout",
      deleteAccount: "/osa/delete",
      security: "/osa/security",
      details: "/osa/details",
    },
    isLoggedIn: () => useSessionStore().isLoggedIn,
    avatarUrl: () => {
      const session = useSessionStore();
      if (!session.isLoggedIn || session.user === null) return null;
      const base = session.baseUrl || window.location.origin;
      return `${base}${endpoints.publicAvatar}?id=${session.user.id}`;
    },
    refresh: async () => {
      await useSessionStore().refreshUser();
    },
  },
  /* 设置页分节：osa.base-url 与 stores/session.ts 的 BASE_URL_KEY 同键 */
  settings: [{ key: "osa.base-url", labelKey: "osa.settings.server-address" }],
  routes: [
    {
      path: "/osa/login",
      component: () => import("./pages/LoginPage.vue"),
    },
    {
      path: "/osa/register",
      component: () => import("./pages/RegisterPage.vue"),
    },
    {
      path: "/osa/me",
      component: () => import("./pages/MePage.vue"),
      meta: { requiresAuth: true },
    },
    {
      path: "/osa/search",
      component: () => import("./pages/SearchPage.vue"),
    },
    {
      path: "/osa/user/:id",
      component: () => import("./pages/UserProfilePage.vue"),
    },
    {
      path: "/osa/profile",
      component: () => import("./pages/ProfileEditPage.vue"),
      meta: { requiresAuth: true },
    },
    {
      path: "/osa/security",
      component: () => import("./pages/SecurityPage.vue"),
      meta: { requiresAuth: true },
    },
    {
      path: "/osa/details",
      component: () => import("./pages/DetailsPage.vue"),
      meta: { requiresAuth: true },
    },
    {
      path: "/osa/avatar",
      component: () => import("./pages/AvatarPage.vue"),
      meta: { requiresAuth: true },
    },
    {
      path: "/osa/logout",
      component: () => import("./pages/LogoutPage.vue"),
      meta: { requiresAuth: true },
    },
    {
      path: "/osa/delete",
      component: () => import("./pages/DeleteAccountPage.vue"),
      meta: { requiresAuth: true },
    },
  ],
  nav: [
    {
      labelKey: "osa.nav.login",
      path: "/osa/login",
      icon: "fa-solid fa-arrow-right-to-bracket",
      visible: () => !useSessionStore().isLoggedIn,
    },
    {
      labelKey: "osa.nav.register",
      path: "/osa/register",
      icon: "fa-solid fa-user-plus",
      visible: () => !useSessionStore().isLoggedIn,
    },
    {
      labelKey: "osa.nav.search",
      path: "/osa/search",
      icon: "fa-solid fa-magnifying-glass",
      visible: () => true,
    },
    {
      labelKey: "osa.nav.me",
      path: "/osa/me",
      icon: "fa-solid fa-user",
      visible: () => useSessionStore().isLoggedIn,
    },
    {
      labelKey: "osa.nav.profileEdit",
      path: "/osa/profile",
      icon: "fa-solid fa-user-pen",
      visible: () => useSessionStore().isLoggedIn,
    },
    {
      labelKey: "osa.nav.avatar",
      path: "/osa/avatar",
      icon: "fa-solid fa-image",
      visible: () => useSessionStore().isLoggedIn,
    },
    {
      labelKey: "osa.nav.logout",
      path: "/osa/logout",
      icon: "fa-solid fa-arrow-right-from-bracket",
      visible: () => useSessionStore().isLoggedIn,
    },
    {
      labelKey: "osa.nav.delete",
      path: "/osa/delete",
      icon: "fa-solid fa-user-minus",
      visible: () => useSessionStore().isLoggedIn,
    },
  ],
  setup(router) {
    configureBaseUrlAccessor(() => useSessionStore().baseUrl);
    router.beforeEach((to) => {
      if (to.meta.requiresAuth === true && !useSessionStore().isLoggedIn) {
        return "/osa/login";
      }
    });
  },
};

export default plugin;
