import { getRegistry } from "../api/oc";
import type { OcRegistryEntry, OcRegistryKind } from "../api/types";

/**
 * 内容注册表消费：GET /public/oc/registry?kind=item|entity|building|recipe →
 * [{name, description, creationTime}]（服务端并行实现中）。每 kind 拉一次缓存；
 * 失败标记 error 供面板重试。除契约字段外，还宽松嗅探条目上的可选能力提示
 * （factory/carrier/inventory/animated/build 等）——服务端未来按需附带，缺席时
 * 相应 UI 区块不渲染、命令靠服务端校验兜底。
 */

export interface RegistryCaps {
  /** 工厂组件提示（batchSize/speedMultiplier 数值可能超 long → 保字符串展示） */
  factory?: { id?: number; batchSize?: string; speedMultiplier?: string };
  carrier?: boolean;
  inventory?: boolean;
  /** 两帧循环动画标记 */
  animated?: boolean;
  /** 建筑占地提示（建造放置 ghost 用） */
  footprint?: { width: number; height: number };
  /** 配方类别提示（produce/train/build；缺席 = 该配方出现在所有下拉） */
  category?: string;
  /** 形态贴图（实体朝向贴图 / 建筑占地贴图，相对路径；缺席 = 矢量精灵回退） */
  textureUrl?: string;
  /** 图标（物品栏等 HTML <img> 用，相对路径；缺席 = fa-icon 兜底） */
  iconUrl?: string;
}

const KINDS: OcRegistryKind[] = ["item", "entity", "building", "recipe"];

const byKind = new Map<OcRegistryKind, OcRegistryEntry[]>();
const loading = new Set<OcRegistryKind>();
const failed = new Set<OcRegistryKind>();

/** 首次访问拉取（幂等，失败可重试） */
export function ensureKind(kind: OcRegistryKind): void {
  if (byKind.has(kind) || loading.has(kind)) return;
  loading.add(kind);
  failed.delete(kind);
  getRegistry(kind)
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

/** 类型名 → 注册表条目（entity/building 两表都查） */
export function entryOf(typeName: string): OcRegistryEntry | null {
  for (const kind of ["entity", "building"] as OcRegistryKind[]) {
    const found = entriesOf(kind).find((entry) => entry.name === typeName);
    if (found !== undefined) return found;
  }
  return null;
}

/** 配方列表（produce/train/build 下拉数据源）；带 category 标记的按类过滤，无标记全显 */
export function recipes(category?: string): OcRegistryEntry[] {
  const all = entriesOf("recipe");
  if (category === undefined) return all;
  return all.filter((entry) => {
    const tag = capsOf(entry).category;
    return tag === undefined || tag === category;
  });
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
  const category = asString(raw["category"]);
  if (category !== undefined) caps.category = category;
  const textureUrl = asString(raw["textureUrl"]);
  if (textureUrl !== undefined) caps.textureUrl = textureUrl;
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
