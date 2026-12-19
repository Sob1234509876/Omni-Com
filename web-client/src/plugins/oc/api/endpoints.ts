/** oc-server 端点常量唯一出处（REST 均经 /oc-api 前缀代理到 :8082，前缀由 client.ts 统一加；路径为服务端真实路径，带 /oc 服务缩写段） */
export const endpoints = {
  worldBootstrap: "/public/oc/world/bootstrap",
  ping: "/public/oc/ping",
  chunk: "/public/oc/chunk",
  entities: "/public/oc/entities",
  entity: "/public/oc/entity",
  registry: "/public/oc/registry",
  i18n: "/public/oc/i18n",
  player: "/private/oc/player",
  playerEntity: "/private/oc/player/entity",
  instructions: "/private/oc/instructions",
  command: "/private/oc/command",
  orders: "/private/oc/orders",
  eventBus: "/private/oc/event-bus",
} as const;
