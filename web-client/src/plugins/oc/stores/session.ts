import { defineStore } from "pinia";

/**
 * OC 身份 = OSA 登录态：JWT 直接复用 OSA 插件持久化的 localStorage 键 `osa.jwt`
 * （oc-server 用 OSA JWKS 验签、按 sub 懒创建玩家，token 与 OSA/OSC 天然通用）。
 * 对齐 osc 插件 stores/session.ts 的取 token 机制；OC 不设独立服务器地址（调试插件
 * 固定走 /oc-api 同源代理）。
 */
const JWT_KEY = "osa.jwt";

export const useOcSessionStore = defineStore("oc-session", {
  state: () => ({
    jwt: localStorage.getItem(JWT_KEY) ?? "",
  }),
  getters: {
    isLoggedIn(state): boolean {
      return state.jwt !== "";
    },
  },
});
