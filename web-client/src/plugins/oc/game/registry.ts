import { getRegistry } from "../api/oc";
import type { OcRegistryEntry, OcRegistryKind } from "../api/types";

/**
 * 内容注册表消费：GET /public/oc/registry?kind=item|entity|building|recipe&lang= →
 * [{name, displayName, description, creationTime}]。每 kind 拉一次缓存；失败标记
 * error 供面板重试。name 是注册名（类型的 nameKey，快照 typeName 与能力嗅探都按
 * 它匹配）；displayName/description 是服务端按 lang 参数解析好的显示文本（键回退），
 * 语言切换时经 setRegistryLang 清缓存后由 ensureAll 重拉。除契约字段外，还宽松
 * 嗅探条目上的可选能力提示（factory/carrier/inventory/animated/build 等）——服务端
 * 未来按需附带，缺席时相应 UI 区块不渲染、命令靠服务端校验兜底。
 */

export interface RegistryCaps {
  /** 工厂组件提示（batchSize/speedMultiplier 数值可能超 long → 保字符串展示） */
  factory?: { id?: number; typeName?: string; batchSize?: string; speedMultiplier?: string };
  carrier?: boolean;
  inventory?: boolean;
  /** 两帧循环动画标记 */
  animated?: boolean;
  /** 建筑占地提示（建造放置 ghost 用） */
  footprint?: { width: number; height: number };
  /** 建筑可站的地块标签（tile-tag 注册名；空/缺席 = 无地面约束） */
  tilesCanBeOn?: string[];
  /** build 配方的输出建筑注册名（客户端据此取贴图、占地等） */
  output?: string;
  /** 配方类别提示（produce/train/build；缺席 = 该配方出现在所有下拉） */
  category?: string;
  /** 形态贴图（实体朝向贴图 / 建筑占地贴图，相对路径；缺席 = 矢量精灵回退） */
  textureUrl?: string;
  /** 炮塔层贴图（相对路径；缺席 = 旧矢量炮塔回退——无炮塔、炮塔无贴图或旧服务端） */
  turretTextureUrl?: string;
  /** 图标（物品栏等 HTML <img> 用，相对路径；缺席 = fa-icon 兜底） */
  iconUrl?: string;
}

const KINDS: OcRegistryKind[] = [
  "item",
  "entity",
  "building",
  "recipe",
  "portal",
  "tile",
  "bullet",
];

const byKind = new Map<OcRegistryKind, OcRegistryEntry[]>();
const loading = new Set<OcRegistryKind>();
const failed = new Set<OcRegistryKind>();

/** 注册表显示文本的语言；语言切换时清缓存，下一次 ensureAll 按新语言重拉 */
let activeLang = "zh-CN";

export function setRegistryLang(lang: string): void {
  if (lang === activeLang) return;
  activeLang = lang;
  reset();
}

/** 首次访问拉取（幂等，失败可重试） */
export function ensureKind(kind: OcRegistryKind): void {
  if (byKind.has(kind) || loading.has(kind)) return;
  loading.add(kind);
  failed.delete(kind);
  getRegistry(kind, activeLang)
    .then((entries) => {
      byKind.set(kind, Array.isArray(entries) ? entries : []);
    })
    .catch(() => {
      failed.add(kind);
    })
    .finally(() => {
      loading.delete(kind);
    });
}

export function ensureAll(): void {
  for (const kind of KINDS) ensureKind(kind);
}

export function entriesOf(kind: OcRegistryKind): OcRegistryEntry[] {
  return byKind.get(kind) ?? [];
}

export function hasFailed(kind: OcRegistryKind): boolean {
  return failed.has(kind);
}

export function isLoading(kind: OcRegistryKind): boolean {
  return loading.has(kind);
}

/**
 * 类型名 → 注册表条目（entity/building/portal/tile/recipe/bullet 六表都查；tile 条目供地图取
 * 材质平均色，recipe 条目让建造配方也能用 capsOfType 取到 output/footprint/tilesCanBeOn，
 * bullet 条目让飞行子弹能按 typeName 取 textureUrl）。
 */
export function entryOf(typeName: string): OcRegistryEntry | null {
  for (const kind of [
    "entity",
    "building",
    "portal",
    "tile",
    "recipe",
    "bullet",
  ] as OcRegistryKind[]) {
    const found = entriesOf(kind).find((entry) => entry.name === typeName);
    if (found !== undefined) return found;
  }
  return null;
}

/**
 * 实体运动学参数（服务端注册表 entity 条目下发的原值）：maxSpeed/accel/decel 单位 =
 * 瓦/tick（加速度为瓦/tick²），正是服务端 OcEngineMovementSystem 每 100ms 积分一次的
 * 量，移动预测按原值复刻服务端运动模型。
 */
export interface EntityKinematics {
  maxSpeed: number;
  accelerationSpeed: number;
  decelerationSpeed: number;
}

/** 类型名 → 实体运动学（entity 表；无条目 / 非实体 / 服务端未带字段 → null，调用方走纯观测回退） */
export function entityKinematics(typeName: string): EntityKinematics | null {
  const entry = entriesOf("entity").find((candidate) => candidate.name === typeName);
  if (entry === undefined) return null;
  const maxSpeed = entry.maxSpeed;
  const accelerationSpeed = entry.accelerationSpeed;
  const decelerationSpeed = entry.decelerationSpeed;
  if (
    maxSpeed === undefined ||
    accelerationSpeed === undefined ||
    decelerationSpeed === undefined
  ) {
    return null;
  }
  return { maxSpeed, accelerationSpeed, decelerationSpeed };
}

/** 类型名 → 转向速率（圈/tick，注册表 entity/building 条目 rotationSpeed 原值；车体与
 * 首门炮共用——注册表无 turret kind）；无条目/未带字段 → null（朝向走匀速插值） */
export function rotationSpeedOf(typeName: string): number | null {
  const value = entryOf(typeName)?.rotationSpeed;
  return value !== undefined && Number.isFinite(value) && value > 0 ? value : null;
}

/** 条目显示名：服务端解析好的 displayName 优先，缺席回退注册名本身 */
export function displayNameOf(entry: OcRegistryEntry): string {
  return entry.displayName ?? entry.name;
}

/**
 * 类型名 → 炮塔射程（瓦；注册表 entity/building 条目的 turretRange 原值 = 服务端子弹寿命 ×
 * 子弹速度）。无条目 / 未带字段 / 非正数 → null：调用方不画射程圈，客户端不自己猜公式。
 */
export function turretRangeOf(typeName: string): number | null {
  const value = entryOf(typeName)?.turretRange;
  return value !== undefined && Number.isFinite(value) && value > 0 ? value : null;
}

/** 类型名 → 显示名（经注册表缓存；无条目 = 键本身） */
export function displayNameOfType(typeName: string): string {
  const entry = entryOf(typeName);
  return entry === null ? typeName : displayNameOf(entry);
}

/** 物品名 → 显示名（item 表；无条目 = 键本身） */
export function displayNameOfItem(itemName: string): string {
  const entry = entriesOf("item").find((candidate) => candidate.name === itemName);
  return entry === undefined ? itemName : displayNameOf(entry);
}

/** 任意内容键 → 显示名（四张表都查；无条目 = 键本身，订单帧/占位提示等杂键用它） */
export function displayNameOfKey(key: string): string {
  for (const kind of KINDS) {
    const entry = entriesOf(kind).find((candidate) => candidate.name === key);
    if (entry !== undefined) return displayNameOf(entry);
  }
  return key;
}

/**
 * 配方列表（produce/train/build 下拉数据源）：服务端在 recipe 条目上发 category
 * 家族标记，这里按入参**精确匹配**过滤——建造配方不再泄漏进工厂生产框。无标记
 * 条目仅作旧服务端兼容回退（仅在列表里完全没有带标记条目时显示）。
 */
export function recipes(category?: string): OcRegistryEntry[] {
  const all = entriesOf("recipe");
  if (category === undefined) return all;
  const tagged = all.filter((entry) => entry.category === category);
  if (tagged.length > 0 || all.every((entry) => entry.category === undefined)) {
    return tagged.length > 0 ? tagged : all;
  }
  return tagged;
}

/**
 * 某工厂类型实际能执行的配方：recipe 条目带 recipeUsers（能执行它的工厂类型注册名）时只保留
 * 列出该类型的；条目没带 recipeUsers、或调用方给不出工厂类型（旧服务端 / 建造配方的建造臂）
 * 时不过滤。返回空数组表示这个工厂没有可执行的该类配方——调用方据此隐藏对应操作区。
 */
export function recipesFor(category: string, factoryType: string | null | undefined): OcRegistryEntry[] {
  const all = recipes(category);
  if (factoryType === null || factoryType === undefined || factoryType === "") return all;
  return all.filter(
    (entry) =>
      entry.recipeUsers === undefined ||
      entry.recipeUsers.length === 0 ||
      entry.recipeUsers.includes(factoryType),
  );
}

/* ---------- 宽松能力嗅探 ---------- */

function asString(value: unknown): string | undefined {
  return typeof value === "string" ? value : undefined;
}

function asNumber(value: unknown): number | undefined {
  return typeof value === "number" && Number.isFinite(value) ? value : undefined;
}

function asBoolean(value: unknown): boolean | undefined {
  return typeof value === "boolean" ? value : undefined;
}

/** 从条目原始 JSON 嗅探可选能力提示（服务端未附带 → 各项 undefined） */
export function capsOf(entry: OcRegistryEntry): RegistryCaps {
  const raw = entry as unknown as Record<string, unknown>;
  const caps: RegistryCaps = {};
  const factory = raw["factory"];
  if (typeof factory === "object" && factory !== null) {
    const f = factory as Record<string, unknown>;
    const factoryCaps: NonNullable<RegistryCaps["factory"]> = {};
    const id = asNumber(f["id"]);
    if (id !== undefined) factoryCaps.id = id;
    const batchSize = asString(f["batchSize"]) ?? asNumber(f["batchSize"])?.toString();
    if (batchSize !== undefined) factoryCaps.batchSize = batchSize;
    const speedMultiplier =
      asString(f["speedMultiplier"]) ?? asNumber(f["speedMultiplier"])?.toString();
    if (speedMultiplier !== undefined) factoryCaps.speedMultiplier = speedMultiplier;
    caps.factory = factoryCaps;
  }
  const carrier = raw["carrier"];
  if (asBoolean(carrier) === true || (typeof carrier === "object" && carrier !== null)) {
    caps.carrier = true;
  }
  const inventory = raw["inventory"];
  if (asBoolean(inventory) === true || (typeof inventory === "object" && inventory !== null)) {
    caps.inventory = true;
  }
  if (asBoolean(raw["animated"]) === true) caps.animated = true;
  const footprint = raw["footprint"];
  if (typeof footprint === "object" && footprint !== null) {
    const f = footprint as Record<string, unknown>;
    const width = asNumber(f["width"]);
    const height = asNumber(f["height"]);
    if (width !== undefined && height !== undefined) {
      caps.footprint = { width, height };
    }
  }
  const tilesCanBeOn = raw["tilesCanBeOn"];
  if (Array.isArray(tilesCanBeOn)) {
    const tags = tilesCanBeOn.filter((tag): tag is string => typeof tag === "string");
    if (tags.length > 0) caps.tilesCanBeOn = tags;
  }
  const output = asString(raw["output"]);
  if (output !== undefined) caps.output = output;
  const category = asString(raw["category"]);
  if (category !== undefined) caps.category = category;
  const textureUrl = asString(raw["textureUrl"]);
  if (textureUrl !== undefined) caps.textureUrl = textureUrl;
  const turretTextureUrl = asString(raw["turretTextureUrl"]);
  if (turretTextureUrl !== undefined) caps.turretTextureUrl = turretTextureUrl;
  const iconUrl = asString(raw["iconUrl"]);
  if (iconUrl !== undefined) caps.iconUrl = iconUrl;
  return caps;
}

/** 类型名 → 能力提示（无条目 = 空对象） */
export function capsOfType(typeName: string): RegistryCaps {
  const entry = entryOf(typeName);
  return entry === null ? {} : capsOf(entry);
}

/** 物品名 → 能力提示（iconUrl 等只在 item 表携带；无条目 = 空对象） */
export function itemCapsOf(itemName: string): RegistryCaps {
  const entry = entriesOf("item").find((candidate) => candidate.name === itemName);
  return entry === undefined ? {} : capsOf(entry);
}

/** 登出清理 */
export function reset(): void {
  byKind.clear();
  loading.clear();
  failed.clear();
}
