import { defineStore } from "pinia";
import { readJwt } from "../../../shared/auth/jwt";

/**
 * OC 身份 = OSA 登录态：JWT 直接复用 OSA 插件持久化的 localStorage 键 `osa.jwt`
 * （oc-server 用 OSA JWKS 验签、按 sub 懒创建玩家，token 与 OSA/OSC 天然通用）。
 * 对齐 osc 插件 stores/session.ts 的取 token 机制；服务器地址走独立键 `oc.base-url`
 * （设置页可改，空 = 同源 /oc-api 代理）。
 */
const BASE_URL_KEY = "oc.base-url";

export const useOcSessionStore = defineStore("oc-session", {
  state: () => ({
    baseUrl: localStorage.getItem(BASE_URL_KEY) ?? "",
  }),
  getters: {
    // 读壳层的响应式副本而不是自己在 state 里存一份：本 store 常在登录之前就被侧边栏的 visible()
    // 创建，存副本就是过期快照，登录后守卫仍判未登录、会把 /osa/me 打回登录页
    jwt(): string {
      return readJwt();
    },
    isLoggedIn(): boolean {
      return this.jwt !== "";
    },
  },
  actions: {
    // 空值 removeItem：与 osa/osc store 的 base-url 约定一致（空 = 同源代理）
    setBaseUrl(url: string) {
      this.baseUrl = url;
      if (url === "") {
        localStorage.removeItem(BASE_URL_KEY);
      } else {
        localStorage.setItem(BASE_URL_KEY, url);
      }
    },
  },
});
