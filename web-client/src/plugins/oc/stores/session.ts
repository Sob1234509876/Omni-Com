import { defineStore } from "pinia";

/**
 * OC 身份 = OSA 登录态：JWT 直接复用 OSA 插件持久化的 localStorage 键 `osa.jwt`
 * （oc-server 用 OSA JWKS 验签、按 sub 懒创建玩家，token 与 OSA/OSC 天然通用）。
 * 对齐 osc 插件 stores/session.ts 的取 token 机制；服务器地址走独立键 `oc.base-url`
 * （设置页可改，空 = 同源 /oc-api 代理）。
 */
const JWT_KEY = "osa.jwt";
const BASE_URL_KEY = "oc.base-url";

export const useOcSessionStore = defineStore("oc-session", {
  state: () => ({
    jwt: localStorage.getItem(JWT_KEY) ?? "",
    baseUrl: localStorage.getItem(BASE_URL_KEY) ?? "",
  }),
  getters: {
    isLoggedIn(state): boolean {
      return state.jwt !== "";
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
