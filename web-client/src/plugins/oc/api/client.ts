/**
 * OC 请求层：借 osc 的 request/requestJson 形状。baseUrl 缺省空 = 当前站点同源 + /oc-api
 * 前缀（Vite 代理去前缀转 :8082，ws:true 覆盖 event-bus 升级请求），配置了绝对 baseUrl
 * （如 http://localhost:8082）则按 http(s)→ws(s) 直连。
 * 错误形状与 osa/osc 同款：业务错误 = 状态码 + description 响应头 + 空 body；
 * 框架错误 = /error JSON（{timestamp,status,error,path}）。
 * private 请求自动带 Authorization: Bearer（jwt 由插件 setup 注入的访问器惰性读取）。
 */

export class ApiError extends Error {
  readonly status: number;
  /** 服务端 description 文案；status 0 表示网络层失败（此时是浏览器原始错误消息） */
  readonly description: string;

  constructor(status: number, description: string) {
    super(description);
    this.name = "ApiError";
    this.status = status;
    this.description = description;
  }
}

export type Query = Record<string, string | number>;

let getJwt: () => string = () => "";

/** 插件 setup 期注入 jwt 访问器；请求时刻才调用（pinia 届时已激活） */
export function configureJwtAccessor(accessor: () => string): void {
  getJwt = accessor;
}

let getBaseUrl: () => string = () => "";

/** 插件 setup 期注入 baseUrl 访问器；请求时刻才调用（设置页改地址后立即生效） */
export function configureBaseUrlAccessor(accessor: () => string): void {
  getBaseUrl = accessor;
}

/** 当前配置的 OC 服务器地址（空串 = 同源 /oc-api 代理）；本地地图缓存的服务器分键用 */
export function currentBaseUrl(): string {
  return getBaseUrl();
}

/** HTTP 路径解析：配置了绝对 baseUrl 直连，否则走 /oc-api 同源代理前缀 + query 串 */
export function resolveHttpPath(path: string, query?: Query): string {
  const base = getBaseUrl();
  if (base !== "") {
    const url = new URL(path, base);
    if (query !== undefined) {
      for (const [key, value] of Object.entries(query)) {
        url.searchParams.set(key, String(value));
      }
    }
    return url.toString();
  }
  const params = new URLSearchParams();
  if (query !== undefined) {
    for (const [key, value] of Object.entries(query)) {
      params.set(key, String(value));
    }
  }
  const suffix = params.size > 0 ? `?${params.toString()}` : "";
  return `/oc-api${path}${suffix}`;
}

/** WS 地址：配置了绝对 baseUrl 按 http(s)→ws(s) 直连，否则同源 /oc-api 前缀；token 走 ?token= */
export function resolveWsUrl(path: string, query: Query): string {
  const base = getBaseUrl();
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query)) {
    params.set(key, String(value));
  }
  if (base !== "") {
    const wsBase = base.replace(/^https:\/\//, "wss://").replace(/^http:\/\//, "ws://");
    return `${wsBase}${path}?${params.toString()}`;
  }
  const protocol = window.location.protocol === "https:" ? "wss://" : "ws://";
  return `${protocol}${window.location.host}/oc-api${path}?${params.toString()}`;
}

export interface RequestOptions {
  method?: "GET" | "POST";
  query?: Query;
  /** POST form 字段（含重复键多值，用于 itemTags=） */
  body?: Record<string, string | string[]>;
  /** POST JSON body（与 body 互斥；Content-Type application/json，camelCase 槽位直绑 DTO） */
  json?: unknown;
  /** 显式传 jwt 覆盖自动注入（一般不传，private 路径自动带 Bearer） */
  jwt?: string;
}

function toFormData(record: Record<string, string | string[]>): FormData {
  const form = new FormData();
  for (const [key, value] of Object.entries(record)) {
    if (Array.isArray(value)) {
      // 重复键多值（服务端 @RequestParam List<String> itemTags）
      for (const item of value) {
        form.append(key, item);
      }
    } else {
      form.append(key, value);
    }
  }
  return form;
}

/** description 头缺省时的兜底：Spring /error JSON 的 error 字段 */
async function fallbackDescription(response: Response): Promise<string> {
  try {
    const body: unknown = await response.json();
    if (typeof body === "object" && body !== null) {
      const error = (body as { error?: unknown }).error;
      if (typeof error === "string" && error !== "") {
        return error;
      }
    }
  } catch {
    /* body 不是 JSON（业务错误空 body / 403 空体），保持空串 */
  }
  return "";
}

export async function request(
  path: string,
  options: RequestOptions = {},
): Promise<Response> {
  const method = options.method ?? "GET";
  const init: RequestInit = { method };
  if (options.json !== undefined && method !== "GET") {
    init.body = JSON.stringify(options.json);
    init.headers = { "Content-Type": "application/json" };
  } else if (options.body !== undefined && method !== "GET") {
    init.body = toFormData(options.body);
  }
  const jwt = options.jwt ?? getJwt();
  if (jwt !== "") {
    init.headers = { ...init.headers, Authorization: `Bearer ${jwt}` };
  }
  let response: Response;
  try {
    response = await fetch(resolveHttpPath(path, options.query), init);
  } catch (error) {
    const reason =
      error instanceof Error && error.message !== ""
        ? error.message
        : "fetch failed";
    throw new ApiError(0, reason);
  }
  if (!response.ok) {
    const description =
      response.headers.get("description") ??
      (await fallbackDescription(response));
    throw new ApiError(response.status, description);
  }
  return response;
}

export async function requestJson<T>(
  path: string,
  options: RequestOptions = {},
): Promise<T> {
  return (await request(path, options)).json() as Promise<T>;
}
