import { createRouter, createWebHashHistory } from "vue-router";
import { getShellUserCenter, plugins } from "./registry/plugins";

export const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    // 刚打开默认停在用户资料页；未登录时由 requiresAuth 守卫接住跳登录页
    { path: "/", redirect: getShellUserCenter()?.pages.me ?? plugins[0]?.home ?? "/" },
    ...plugins.flatMap((plugin) => plugin.routes),
    // 壳层自带路由：设置页（占位，样式后续研究）
    {
      path: "/settings",
      component: () => import("./shell/SettingsPage.vue"),
    },
  ],
});

for (const plugin of plugins) {
  plugin.setup?.(router);
}
