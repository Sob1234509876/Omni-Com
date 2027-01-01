import { ref } from "vue";

/**
 * OSA 登录态的响应式内存副本。JWT 的持久化键只有一个（`osa.jwt`），写入口也只有一个：
 * osa 插件 session store 的登录 / 登出。osc、oc 插件的 session store 只读不写。
 *
 * 放在壳层而不是让各 store 自己读 localStorage：那两个 store 常在登录之前就被侧边栏的
 * visible() 创建，各自在 state 里存一份就是过期快照（登录后仍判未登录）；而 Pinia getter
 * 底层是 computed，只读 localStorage 的 getter 没有响应式依赖，算一次就永久缓存。
 */
const JWT_KEY = "osa.jwt";

const jwt = ref(localStorage.getItem(JWT_KEY) ?? "");

/** 当前 JWT；空串 = 未登录。响应式：登录 / 登出后读取方立即拿到新值 */
export function readJwt(): string {
  return jwt.value;
}

let cachedSubToken: string | null = null;
let cachedSub: string | null = null;

/**
 * JWT payload 的 sub（OSA 用户标识）；空/解不出 = null。按 token 字符串缓存解析结果：
 * 地图缓存等高频调用方会反复读账号标识，不能每次都 atob + JSON.parse。登录/登出/换号时
 * token 变了自动重算。
 */
export function readJwtSub(): string | null {
  const token = readJwt();
  if (token === cachedSubToken) return cachedSub;
  cachedSubToken = token;
  cachedSub = null;
  if (token === "") return cachedSub;
  const parts = token.split(".");
  const payload = parts[1];
  if (parts.length !== 3 || payload === undefined) return cachedSub;
  const normalized = payload.replaceAll("-", "+").replaceAll("_", "/");
  const padded = normalized + "=".repeat((4 - (normalized.length % 4)) % 4);
  try {
    const claims: unknown = JSON.parse(window.atob(padded));
    const sub = (claims as { sub?: unknown }).sub;
    if (typeof sub === "string" && sub !== "") cachedSub = sub;
    else if (typeof sub === "number") cachedSub = String(sub);
  } catch {
    cachedSub = null;
  }
  return cachedSub;
}

/** 唯一写入口：同步内存副本与 localStorage（空值 removeItem） */
export function writeJwt(value: string): void {
  jwt.value = value;
  if (value === "") {
    localStorage.removeItem(JWT_KEY);
  } else {
    localStorage.setItem(JWT_KEY, value);
  }
}

// 其它标签页登录 / 登出时跟进（storage 事件不在写入的那个页面触发，同页写入走 writeJwt）
window.addEventListener("storage", (event) => {
  if (event.key === null || event.key === JWT_KEY) {
    jwt.value = localStorage.getItem(JWT_KEY) ?? "";
  }
});
