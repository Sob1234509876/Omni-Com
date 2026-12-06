import { createRouter, createWebHashHistory } from "vue-router";
import { plugins } from "./registry/plugins";

export const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: "/", redirect: plugins[0]?.home ?? "/" },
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
