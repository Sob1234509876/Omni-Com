/** oc-server 端点常量唯一出处（REST 均经 /oc-api 前缀代理到 :8082，前缀由 client.ts 统一加） */
export const endpoints = {
  worldBootstrap: "/public/world/bootstrap",
  ping: "/public/ping",
  chunk: "/public/chunk",
  entities: "/public/entities",
  registry: "/public/registry",
  player: "/private/player",
  instructions: "/private/instructions",
  command: "/private/command",
  orders: "/private/orders",
  eventBus: "/private/event-bus",
} as const;
