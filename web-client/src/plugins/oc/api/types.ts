/**
 * oc-server JSON 契约类型（逐字段对齐 oc-server-api 的 DTO 与 service 帧形状）。
 * health/shield 按服务端契约走 natural-parseable 字符串（数量可能超 long）。
 */

/** GET /public/oc/world/bootstrap 的 world 字段（OcApiWorld，id 为字符串 "default"） */
export interface OcWorld {
  id: string;
  creationTime: number;
  contentVersion: number;
  seed: number;
}

/** bootstrap 的维度条目（OcApiDimension，id 是维度在扁平列表里的序号） */
export interface OcDimension {
  id: number;
  name: string;
  seed: number;
}

/** GET /public/oc/world/bootstrap 响应（engineName/mapName 为新增字段，旧服务端缺席按未知展示） */
export interface OcBootstrap {
  world: OcWorld | null;
  dimensions: OcDimension[];
  engineName?: string;
  mapName?: string;
}

/**
 * GET /public/oc/ping 响应（测 RTT + 客户端时钟对齐基准）。
 * tps = 服务端最近一秒内实测完成的 tick 数（不是配置频率：tick 超时会让它掉到 10 以下）；
 * 旧服务端不带该字段
 */
export interface OcServerTime {
  serverTime: number;
  tps?: number;
}

/** GET /public/oc/registry 的 kind 查询值（引擎按内容接口分注册表） */
export type OcRegistryKind =
  | "item"
  | "entity"
  | "building"
  | "recipe"
  | "portal"
  | "tile"
  | "bullet";

/**
 * GET /public/oc/registry?kind=<kind> 响应条目（OcEngineApiRegistry 值的最小投影：
 * name/description/creationTime）。服务端并行实现中；其余字段（组件能力提示等）
 * 由 game/registry.ts 以宽松方式嗅探，缺席时相应 UI 区块不渲染。
 */
export interface OcRegistryEntry {
  /** 注册名 = 类型的 nameKey（lang 键），客户端能力嗅探与快照 typeName 都按它匹配 */
  name: string;
  /** 服务端按 lang 参数解析好的显示名（语言包缺席时回退为键本身） */
  displayName: string;
  /** 服务端按 lang 参数解析好的描述文本（语言包缺席时回退为键本身） */
  description: string;
  creationTime: number;
  /**
   * 实体条目运动学参数（仅 entity kind 携带；单位 = 瓦/tick，加速度为瓦/tick²，服务端
   * OcEngineMovementSystem 的原值）。客户端当前不做预测（位置直写），仅原样透出；
   * 缺席（旧服务端/非实体 kind）为 undefined。
   */
  maxSpeed?: number;
  accelerationSpeed?: number;
  decelerationSpeed?: number;
  /** 转向速率（圈/tick，1.0 = 一 tick 转满一圈） */
  rotationSpeed?: number;
  /**
   * 炮塔射程（仅 entity/building kind 的带炮塔类型携带；单位 = 瓦，= 服务端
   * 子弹寿命 × 子弹速度）。选中单位时客户端按它画射程圈；缺席/非正数 = 不画。
   */
  turretRange?: number;
  /**
   * 炮塔层贴图（仅 entity/building kind 的带炮塔类型携带；= 首个炮塔类型的贴图地址，相对
   * /public/oc/texture?kind=turret&name=... 路径）。绘制炮塔层时优先贴图；缺席（无炮塔、
   * 炮塔无贴图或旧服务端）= 旧矢量炮塔回退。
   */
  turretTextureUrl?: string;
  /**
   * 建造占地（仅 building 条目与 build 配方条目携带）：宽高（瓦片）。build 配方的占地取
   * 自其输出建筑，供客户端在建造放置时按真实大小绘制建筑预览。
   */
  footprint?: { width: number; height: number };
  /**
   * 建筑可站的地块标签（tile-tag 注册名；仅 building 与 build 配方条目携带）。空数组 =
   * 无地面约束；客户端逐格比对 chunk view 的 paletteTags 判断哪些格子可建。
   */
  tilesCanBeOn?: string[];
  /** build 配方的输出建筑注册名（仅 build 配方条目携带；客户端据此取建筑贴图等） */
  output?: string;
  /** 配方家族标记（仅 recipe kind：produce/train/build），选择器按它精确过滤 */
  category?: string;
  /** 配方材料行（item 注册名 + 精确数量字符串；仅 recipe kind 携带） */
  inputs?: Array<{ name: string; amount: string }>;
  /**
   * 能执行该配方的类型注册名（工厂类型键；produce/train；建造配方为建造臂类型键）。工厂只应
   * 提供列出自己的配方；缺席（旧服务端 / 未声明使用者）视为不限。
   */
  recipeUsers?: string[];
}

/** GET /private/oc/player（OcApiPlayer，首次调用触发服务端生成 avatar 实体） */
export interface OcPlayer {
  id: number;
  joinTime: number;
  currentDimensionId: number | null;
}

/**
 * GET /private/oc/player/entity 响应（玩家 avatar 实体的定位投影）。dimension 是字符串
 * （维度名，与 OcDimension.name 对齐）；404（description "Player entity not found"）=
 * avatar 实体尚未生成，前端给"未生成"提示而非报错。
 */
export interface OcPlayerEntity {
  entityId: number;
  dimension: string;
  x: number;
  y: number;
}

/* ---------- 实体组件实例详情（OcServerApiEntity 的四个可空汇总槽位） ---------- */

/**
 * 工厂组件快照：id 是组件实例 id = PRODUCE/TRAIN 命令的 componentId 槽位；
 * batchSize/speedMultiplier 为十进制字符串；recipeName = 执行中订单的配方（空闲 null）。
 */
export interface OcFactoryDetail {
  id: number;
  /** 工厂组件类型注册名：决定它实际能执行哪些配方（配方条目的 recipeUsers）；旧服务端缺席 */
  typeName?: string;
  batchSize: string;
  speedMultiplier: string;
  recipeName: string | null;
}

/** 载具组件快照：id 是组件实例 id = BOARD/DEBARK 命令的 componentId 槽位；cargo 按乘员体型分组 */
export interface OcCarrierDetail {
  id: number;
  cargo: Array<{ typeName: string; count: number }>;
  /** 载具容量上限（crew 槽位合计，十进制字符串）；容量条分母；旧服务端缺席 */
  maxSize?: string;
  /** 已占 crew 槽位（乘员 crewSize 之和，十进制字符串）；容量条分子；旧服务端缺席 */
  usedSpace?: string;
}

/** 库存组件快照：id 是库存实例 id = LOAD/UNLOAD/TRANSFER 命令的 inventoryId 槽位；amount 十进制字符串 */
export interface OcInventoryDetail {
  id: number;
  items: Array<{ name: string; amount: string }>;
  /** 服务端按条数上限截断物品列表时的标记（完整地面不进帧） */
  truncated: boolean;
}

/** 建造者组件快照：id 是组件实例 id = BUILD 命令的 componentId 槽位；speed 十进制字符串 */
export interface OcBuilderDetail {
  id: number;
  speed: string;
}

/**
 * 宿主行上的一个传送门组件（OcServerApiEntity.Portal）：id = PORTAL 命令的 componentId
 * 槽位；flow/maxFlow 是十进制字符串。服务端把 flow 量化到档位（上限的 5% 与 1 单位取大）
 * 后下发，所以回充只在跨档时才改变行值；满额时 flow == maxFlow。
 */
export interface OcPortalDetail {
  id: number;
  flow: string;
  maxFlow: string;
}

/** 组件详情槽位（实体行统一携带；实体无该组件时为 null；建筑行只带 factory/inventories/portals） */
interface OcEntityComponentSlots {
  factory?: OcFactoryDetail | null;
  /** 载具组件（每个 carrier 一条；每单位可挂多个）；null = 无该组件。全量行始终携带 → 整体替换 */
  carriers?: OcCarrierDetail[] | null;
  inventories?: OcInventoryDetail[] | null;
  builder?: OcBuilderDetail | null;
  /** 挂载的传送门组件（每个一根能量条）；null = 无该组件。全量行始终携带 → 整体替换 */
  portals?: OcPortalDetail[] | null;
}

/** GET /public/oc/chunk 的实体条目（OcApiEntity；radius 为新增字段，缺席按 0.3 兜底） */
export interface OcEntity extends OcEntityComponentSlots {
  id: number;
  typeName: string;
  dimensionId: number;
  x: number;
  y: number;
  rotation: number;
  health: string;
  shield: string;
  radius?: number;
  /**
   * 仅出现在按 ID 拉取（/public/oc/entity）的建筑行上：占地尺寸。ingest 据此把该行
   * 分流进建筑表（applyChange 的建筑分支按 width 判别行形态）。
   */
  width?: number;
  height?: number;
  /** 阵营注册名（选中圈按阵营着色） */
  team?: string;
  /** 第一门炮的朝向（圈）；坦克等带炮塔单位渲染炮塔用 */
  turretRotation?: number;
  /** 类型生命/护盾上限（十进制字符串；血条/盾条分母） */
  maxHealth?: string;
  maxShield?: string;
  /** 签署归属的玩家 id（阵营色推导；未签署 = null） */
  ownerId?: number | null;
  /** 施工中标记（仅建筑行携带：按 ID 拉到的施工态建筑） */
  isBuilding?: boolean;
  /** 施工态旧键：部分服务端版本因 getter 命名输出 `building` 而非 `isBuilding`，客户端两键兼容读取 */
  building?: boolean;
}

/**
 * GET /public/oc/chunk 的建筑条目（OcApiBuilding，x/y 是瓦片整数坐标）。WS
 * entity-update 的建筑行同形，工厂/库存详情槽位随行携带（面板建筑条目的
 * 生产/库存段数据源；无该组件 = null/缺席，旧服务端两槽位都缺席）。
 */
export interface OcBuilding {
  id: number;
  typeName: string;
  dimensionId: number;
  x: number;
  y: number;
  width: number;
  height: number;
  health: string;
  shield: string;
  /** 阵营注册名（选中圈着色；缺席保留客户端已有值） */
  team?: string;
  /** 第一门炮的朝向（圈）；turret-post 等带炮塔建筑渲染炮管用，缺席 = 无炮塔 */
  turretRotation?: number;
  /** 类型生命/护盾上限（十进制字符串；血条/盾条分母） */
  maxHealth?: string;
  maxShield?: string;
  /** 施工中标记：true = 建造订单未完成（半透明渲染、不可操作、不回血、可被攻击） */
  isBuilding: boolean;
  /** 施工态旧键（同 OcEntity.building；服务端两个版本之间兼容） */
  building?: boolean;
  /** 签署归属的玩家 id（行上无 team 时选中圈色由它推导） */
  ownerId?: number | null;
  factory?: OcFactoryDetail | null;
  inventories?: OcInventoryDetail[] | null;
  /** 挂载的传送门组件（每个一根能量条）；null = 无该组件 */
  portals?: OcPortalDetail[] | null;
}

/**
 * 已放置的传送门（OcServerApiPortal）：x/y 是锚点瓦片整数坐标（2×2 占地的左上角），
 * 目的地三槽位在门未配对时为 null（客户端按惰性门渲染）；id 是组件实例 id =
 * PORTAL 命令的 componentId 槽位。传送门不持久化（服务端重启即无）。
 * flow/maxFlow（十进制字符串）是量化后的流量预算；旧服务端缺席 → 不画能量条。
 */
export interface OcPortal {
  id: number;
  typeName: string;
  dimensionId: number;
  x: number;
  y: number;
  destinationDimensionId: number | null;
  destinationX: number | null;
  destinationY: number | null;
  flow?: string | null;
  maxFlow?: string | null;
}

/**
 * GET /public/oc/chunk 渲染指令条目（SingleColorRenderInstruction，服务端按 palette 类型下发）。
 * type 恒为 "single-color"；renders 与 palette 一一对应，第 i 条描述 palette[i] 类型瓦片；
 * color 为 "#RRGGBB"，每格颜色 = renders[indices[cell]].color，直接作为画布 fillStyle。
 */
export interface SingleColorRenderInstruction {
  type: "single-color";
  color: string;
}

/** GET /public/oc/chunk 响应（OcServerChunkView；x/y 是区块坐标，瓦片坐标 = 区块 × 64） */
export interface OcChunkView {
  dimensionId: number;
  x: number;
  y: number;
  creationDate: number;
  palette: string[];
  /** 行主序瓦片网格，每个值是 palette 的下标，长度 4096（主路径与兜底路径共用） */
  indices: number[];
  /**
   * 每类地块携带的 tile-tag 注册名，与 palette 一一对应（第 i 项属于 palette[i]）。
   * 建造预览逐格判断是否落在可建地块上；缺席 = 旧服务端，客户端按“未知”处理。
   */
  paletteTags?: string[][];
  /** 渲染指令（与 palette 一一对应的每类型一条，长度 == palette 长度）；缺失或长度不符时前端回退 palette+indices */
  renders: SingleColorRenderInstruction[];
  entities: OcEntity[];
  buildings: OcBuilding[];
  /** 锚点落在本区块的传送门（新契约字段；旧服务端缺席按无门处理） */
  portals?: OcPortal[];
}

/** GET /private/oc/instructions 条目（OcApiInstruction，name 兼作存储 id） */
export interface OcInstruction {
  name: string;
  mode: string;
  sourceInventoryId: number;
  targetInventoryId: number;
  itemWhiteList: string[];
  itemBlackList: string[];
  amount: string;
  /** 完成多少轮后自注销；0 = 无限轮 */
  loops: number;
  /** 两次实际派发之间的最小 tick 间隔；0 = 不限速 */
  intervalTicks: number;
}

/**
 * POST /private/oc/command 的 type 枚举（OcApiCommandType，@JsonValue 杠式 wire 名；
 * 服务端 fromJson 同时容错旧式大写下划名，但客户端统一发 kebab）。
 */
export type OcCommandType =
  | "move"
  | "build"
  | "produce"
  | "attack"
  | "attack-move"
  | "train"
  | "action"
  | "transfer"
  | "load"
  | "unload"
  | "portal"
  | "board"
  | "debark"
  | "instruction-set"
  | "instruction-cancel"
  | "enter-portal"
  | "pause-orders"
  | "resume-orders"
  | "cancel-orders";

/** POST /private/oc/command 成功回显（OcApiCommand，载荷槽位按 type 可空） */
export interface OcCommand {
  id: number;
  playerId: number;
  type: OcCommandType;
  createTime: number;
  entityId: number | null;
  componentId: number | null;
  sourceInventoryId: number | null;
  targetInventoryId: number | null;
  recipeName: string | null;
  amount: string | null;
  dimensionId: number | null;
  x: number | null;
  y: number | null;
  unitName: string | null;
  actionName: string | null;
  rallyDimensionId: number | null;
  rallyX: number | null;
  rallyY: number | null;
  instructionName: string | null;
  instructionMode: string | null;
  itemTags: string[] | null;
  loops: number;
  intervalTicks: number;
}

/**
 * POST /private/oc/command 的 JSON 载荷（Content-Type application/json，camelCase 槽位直绑
 * OcApiCommand）。数值槽位发 number（Jackson 直接绑 Long/Double），amount 保持 natural
 * 字符串；空槽位直接省略，服务端按 type 校验 exactly-once。id/playerId/createTime 由
 * 服务端盖章，客户端不发。
 *
 * 各类型的必填槽位（exactly-one）：
 * - board：entityId（进舱实体）+ componentId（carrier）
 * - debark：componentId（carrier，取其载具实体执行）
 * - train：componentId（factory）+ recipeName（训练配方，经实体配方注册表解析，
 *   训出的单位类型由配方携带；不再发 unitName）+ 可选 rally 三件套
 * - action：entityId + actionName
 */
export interface OcCommandPayload {
  entityId?: number;
  componentId?: number;
  sourceInventoryId?: number;
  targetInventoryId?: number;
  recipeName?: string;
  amount?: string;
  dimensionId?: number;
  x?: number;
  y?: number;
  actionName?: string;
  rallyDimensionId?: number;
  rallyX?: number;
  rallyY?: number;
  instructionName?: string;
  instructionMode?: string;
  itemTags?: string[];
  /** INSTRUCTION_SET 生命周期：完成多少轮后自注销；0 = 无限轮（缺省） */
  loops?: number;
  /** INSTRUCTION_SET 派发限速：最小 tick 间隔；0 = 不限速（缺省） */
  intervalTicks?: number;
  /**
   * 队列追加开关（move/attack-move/attack/enter-portal 的顶层布尔）：缺省/false = 打断
   * 当前订单队列后执行；true = 追加到队尾（Shift+右键）。
   */
  append?: boolean;
  /** ENTER_PORTAL：进门的实体 id 列表（一次命令多个实体；建筑不传送） */
  entityIds?: number[];
  /** ENTER_PORTAL：目标传送门组件实例 id（已放置的门 = OcPortal.id；带传送门组件的单位 = portals[0].id） */
  portalId?: number;
  /** MOVE_GROUP：true = 攻击移动（路上遇敌照打），false/缺省 = 普通移动 */
  attackMove?: boolean;
}

/** order-update 帧 current/pending 条目（服务端手工 Map 摘要，按订单类型挑字段） */
export interface OcOrderSummary {
  type: string;
  issuer: string;
  timeout: number;
  totalWork: string;
  /** 队列暂停态（pause-orders/resume-orders 切换）：true = 推进冻结，面板显示恢复按钮 */
  paused?: boolean;
  destinationX?: number;
  destinationY?: number;
  targetId?: number;
  unitName?: string;
  rallyX?: number;
  rallyY?: number;
  recipeName?: string;
  amount?: string;
  x?: number;
  y?: number;
  actionName?: string;
}

/**
 * order-update 帧（订单队列 current 变化或 progress 节流刷新，按 hostKind 区分队列）。帧不带
 * pending 列表（只有 REST 快照带）。hostId 按 hostKind：entity = 宿主实体 id；
 * factory = 工厂组件实例 id（不是宿主 id）；builder = 实体宿主时为宿主实体 id、建筑宿主时
 * 为建造臂组件 id。
 */
export interface OcOrderUpdateFrame {
  event: "order-update";
  hostKind: "entity" | "factory" | "builder";
  hostId: number;
  /** 队列暂停态（服务端在队列层级下发，current 为 null 时也有）；旧服务端缺席 */
  paused?: boolean;
  current: OcOrderSummary | null;
  progress: string;
  fraction: number;
  /** dropped = 订单失败被丢弃（引擎侧拒绝：满仓/容器离场等）；旧服务端不下发该值 */
  state: "queued" | "running" | "done" | "timeout" | "dropped" | "failed" | "interrupted";
}

/** GET /private/oc/orders 响应（订单队列快照：current + progress + pending 摘要） */
export interface OcOrderSnapshot {
  current: OcOrderSummary | null;
  progress: string;
  fraction: number;
  state: OcOrderUpdateFrame["state"];
  pending: OcOrderSummary[];
  /** 队列暂停态（服务端在队列层级下发）：true = 面板显示恢复按钮 */
  paused?: boolean;
}

/* ---------- 创造模式（/private/oc/creative*；enabled = 化身是创造玩家体，只读——
 * 开关不在客户端：由管理员改数据把玩家设为创造模式玩家，重新进世界生效） ---------- */

/** GET /private/oc/creative 响应；entityId = 创造体实体 id（未开启时 null；客户端据此重锚化身） */
export interface OcCreativeStatus {
  enabled: boolean;
  entityId: number | null;
}

/** POST /private/oc/creative/give 响应（amount = 入包后该物品在化身第一个库存的最终总量） */
export interface OcCreativeGiveResult {
  entityId: number;
  inventoryId: number;
  itemName: string;
  amount: string;
}

/** POST /private/oc/creative/build 响应（即时落成的建筑锚点；x/y = footprint 左上角瓦片坐标） */
export interface OcCreativeBuildResult {
  id: number;
  x: number;
  y: number;
}

/** POST /private/oc/creative/spawn 响应（落点生成的实体 id 列表，顺序同生成数量） */
export interface OcCreativeSpawnResult {
  entityIds: number[];
}

/** POST /private/oc/creative/kill 响应（被移除的实体/建筑 id；404 = 该点没有可移除对象） */
export interface OcCreativeKillResult {
  id: number;
}

/**
 * 全量实体变更行（REST 快照/按 ID 拉取）。实体行带 rotation 无 width/height；四个组件详情槽位
 * **不随行**（低频状态走 entity-changed ID 通道拉取）：槽位缺席 = 未变，保留客户端已
 * 有值；显式 null = 确认无该组件（REST 快照全量行的语义）。建筑行带 width/height（瓦
 * 片整数）无 rotation，详情槽位只带 factory/inventories。
 */
export interface OcEntityChangeLine extends OcEntityComponentSlots {
  id: number;
  typeName: string;
  kind: "add" | "set" | "remove";
  dimensionId: number;
  x: number;
  y: number;
  rotation?: number;
  width?: number;
  height?: number;
  /** 半径（瓦片单位）；缺席按 0.3 兜底 */
  radius?: number;
  health: string;
  shield: string;
  /** 阵营注册名（选中圈着色；缺席保留客户端已有值） */
  team?: string;
  /** 第一门炮的朝向（圈）；坦克等带炮塔单位渲染炮塔用 */
  turretRotation?: number;
  /** 类型生命/护盾上限（十进制字符串；血条/盾条分母） */
  maxHealth?: string;
  maxShield?: string;
  /** 签署归属的玩家 id（阵营色推导） */
  ownerId?: number | null;
  /** 施工中标记（建筑行） */
  isBuilding?: boolean;
  /** 施工态旧键（同 OcEntity.building） */
  building?: boolean;
}

/** 行上的施工态：isBuilding 与旧键 building 任一为严格 true（building 也可能是别的形状，只认布尔） */
export function rowIsBuilding(row: { isBuilding?: boolean; building?: boolean }): boolean | undefined {
  if (row.isBuilding !== undefined) return row.isBuilding;
  return row.building === true ? true : undefined;
}

/**
 * portal-update 帧：一个传送门的放置/目的地/流量变更（独立的广播帧）。
 * kind = add|set 为放置/目的地更新（upsert），remove = 拆除；目的地三槽位未配对时为 null。
 * flow 只在跨档时触发 set，另外服务端每 20 tick 把所有已放置的门整体重发一次 set
 * （丢帧自愈）；流量满时 flow == maxFlow（不画条）。
 */
export interface OcPortalUpdateFrame {
  event: "portal-update";
  id: number;
  typeName: string;
  kind: "add" | "set" | "remove";
  dimensionId: number;
  x: number;
  y: number;
  destinationDimensionId: number | null;
  destinationX: number | null;
  destinationY: number | null;
  flow?: string | null;
  maxFlow?: string | null;
}

/** WS 变更行与 REST 实体/建筑统一后的本地实时对象视图（width 非空 = 建筑） */
export interface OcLiveObject {
  id: number;
  typeName: string;
  dimensionId: number;
  x: number;
  y: number;
  rotation: number | null;
  width: number | null;
  height: number | null;
  health: string;
  shield: string;
}

/** 变更行 → 实时对象 */
export function changeToLive(line: OcEntityChangeLine): OcLiveObject {
  return {
    id: line.id,
    typeName: line.typeName,
    dimensionId: line.dimensionId,
    x: line.x,
    y: line.y,
    rotation: line.rotation ?? null,
    width: line.width ?? null,
    height: line.height ?? null,
    health: line.health,
    shield: line.shield,
  };
}

/** REST 实体 → 实时对象 */
export function entityToLive(entity: OcEntity): OcLiveObject {
  return {
    id: entity.id,
    typeName: entity.typeName,
    dimensionId: entity.dimensionId,
    x: entity.x,
    y: entity.y,
    rotation: entity.rotation,
    width: null,
    height: null,
    health: entity.health,
    shield: entity.shield,
  };
}

/** REST 建筑 → 实时对象 */
export function buildingToLive(building: OcBuilding): OcLiveObject {
  return {
    id: building.id,
    typeName: building.typeName,
    dimensionId: building.dimensionId,
    x: building.x,
    y: building.y,
    rotation: null,
    width: building.width,
    height: building.height,
    health: building.health,
    shield: building.shield,
  };
}

/**
 * entity-changed 帧：需要重新拉行的 ID 通知——位置/朝向变化（服务端按 tick 判定，位置 3
 * 位小数、朝向 4 位小数量化后为零 = 不报；没有单独的 movement 帧，绝对位置只在这些拉回
 * 的行里）与详情变更（组件槽位 + 血量/护盾）。客户端把 ids 排进一次批量拉取
 * （getEntitiesByIds）后逐行入表；removed = 已离场实体（客户端本地清理）。单帧每列表
 * 最多 256 个 id，溢出部分下一周期续报。两个列表都可空（该帧仅在任一非空时发送）。
 */
export interface OcEntityChangedFrame {
  event: "entity-changed";
  ids: number[];
  removed: number[];
}

/**
 * 飞行中的一颗子弹（bullets 帧的行）：服务端每 tick 推送该维度全部存活子弹的绝对状态。
 * id 与实体共用同一数字 id 空间；x/y/rotation 是本 tick 的权威值。客户端只在相邻两个
 * 服务端样本之间做 100ms 平滑滑动（和实体同一节奏），不做向前外推；命中前最后一帧就是
 * 接触点，下一帧子弹与目标一起消失。speed（瓦/tick）随协议保留，客户端绘制不再使用。
 * team 是开火方阵营注册名（无贴图时回退着色用）。
 */
export interface OcBulletRow {
  id: number;
  typeName: string;
  dimensionId: number;
  x: number;
  y: number;
  rotation: number;
  speed: number;
  team?: string | null;
}

/**
 * bullets 帧：该维度当前全部存活子弹的全量列表（不是增量）。客户端按帧整体替换该维度的
 * 子弹表——不在本帧里的旧子弹 = 接触已结算/目标消失/寿命结束；最后一颗子弹消失后服务端会
 * 连续重发几 tick 空列表来收尾（防止单帧丢失留下幽灵弹）。帧按维度路由，只发给订阅了该维度
 * 的会话。
 */
export interface OcBulletsFrame {
  event: "bullets";
  dimensionId: number;
  tick: number;
  bullets: OcBulletRow[];
}

/** 入站帧联合（按 event 字段区分；未知 event 由调用方忽略） */
export type OcEventFrame =
  /**
   * subscribe 订阅帧的即时回应（服务端契约并行实现中）：该维度当前全部已加载区块的
   * 实体全量快照（元素形状同 OcEntity，与 REST 全量校准行一致）；客户端
   * 以此替换该维度旧实体表，解决"订阅前已存在的实体永远不可见"（刷新后世界空白）。
   */
  | { event: "snapshot"; dimensionId: number; tick: number; entities: OcEntity[] }
  | { event: "chunk"; dimensionId: number; x: number; y: number }
  | { event: "instruction-update"; name: string; state: string }
  | OcEntityChangedFrame
  | OcBulletsFrame
  | OcPortalUpdateFrame
  | OcOrderUpdateFrame;

/** 事件日志条目（调试用：WS 原始帧摘要） */
export interface OcEventLogItem {
  time: string;
  event: string;
  summary: string;
}
