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
