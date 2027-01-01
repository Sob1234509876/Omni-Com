<script setup lang="ts">
import { computed, onActivated, onDeactivated, onMounted, onUnmounted, watch } from "vue";
import { useI18n } from "vue-i18n";
import GameCanvas from "../components/GameCanvas.vue";
import FollowBadge from "../components/FollowBadge.vue";
import DebugOverlay from "../components/DebugOverlay.vue";
import PlayerLocator from "../components/PlayerLocator.vue";
import RadarBox from "../components/RadarBox.vue";
import TravelMap from "../components/TravelMap.vue";
import WorldTools from "../components/WorldTools.vue";
import SelectionPanel from "../components/SelectionPanel.vue";
import SelectionList from "../components/SelectionList.vue";
import {
  getBootstrap,
  getEntities,
  getEntitiesByIds,
  getPlayer,
  getPlayerEntity,
} from "../api/oc";
import {
  disconnectEventBus,
  ensureEventBus,
  eventBusStatusRef,
  eventBusUrl,
  onEvent,
  subscribe,
} from "../composables/event-bus";
import { debugToast, showError } from "../errors";
import { useOcSessionStore } from "../stores/session";
import {
  creativeEnabled,
  creativePlacing,
  refreshCreativeStatus,
  resetLocal as resetCreative,
} from "../game/creative";
import * as chunks from "../game/chunks";
import { CHUNK_TILES, ENTITY_CHANGED_BATCH_CAP } from "../game/constants";
import { gameCamera } from "../game/camera";
import { startPingLoop, stopPingLoop } from "../game/debug";
import { startCloseGuard, stopCloseGuard } from "../game/closeGuard";
import * as ordersCache from "../game/orders";
import * as registry from "../game/registry";
import { loadContentTexts, resetContentTexts } from "../game/i18n";
import * as textures from "../game/textures";
import { ensureWaypointsLoaded, resetWaypoints } from "../game/waypoints";
import {
  applyOrderUpdate,
  applyRemovals,
  applyBullets,
  removeEntityEverywhere,
  applyPortalUpdate,
  applySnapshot,
  bootstrap as worldBootstrap,
  currentDimensionId,
  ingestEntities,
  pendingCenter,
  playerId,
  selectedIds,
  buildPlacing,
  resetWorld,
  selectOnly,
  switchDimension,
  buildings,
  entities,
} from "../game/state";

/**
 * OC 游戏主页面（全屏 canvas 世界视图，叠在 TopNav + 侧轨框架内）：
 * - 引导：bootstrap（world/dimensions/engineName/mapName）→ getPlayer（avatar 生成）
 *   → WS 连接 → 订阅当前维度；
 * - WS 帧分发：entity-changed → 变更 ID（位置/朝向/详情）批量拉取 + 移除清理 /
 *   snapshot → 订阅维度全量快照替换 / chunk 就绪 → 区块缓存重拉 / order-update →
 *   订单快照热更新 / bullets → 该维度存活子弹全量替换（客户端按相邻服务端样本平滑滑动，不做外推）；
 * - 生命周期：登录后连接（token 走查询参数），登出断开并清空世界；断线 3s 重连
 *   （composables/event-bus）；KeepAlive 离页暂停 ping 采样。
 */
const { t, locale } = useI18n();
const session = useOcSessionStore();

/** 服务端语言包语言代码：vue-i18n 当前 locale 的 zh 归 zh-CN，其余 en-US */
function contentLang(): string {
  return locale.value.toLowerCase().startsWith("zh") ? "zh-CN" : "en-US";
}

const unsubscribers: Array<() => void> = [];
let entityPollTimer: number | null = null;
let wired = false;
/** 已警告过 dropped 的实体 id：连续 dropped 帧只警告一次，离开失败态后重新武装 */
const droppedToasted = new Set<number>();

/* ---------- WS 帧接线（幂等；处理器集合随页面卸载解绑） ---------- */
function wireEvents(): void {
  if (wired) return;
  wired = true;
  unsubscribers.push(
    onEvent("snapshot", (frame) => {
      // 订阅回应全量快照：清该维度旧实体后重放（实体条目走 entity-update 同款写入）
      applySnapshot(frame.dimensionId, frame.entities, performance.now());
    }),
    onEvent("chunk", (frame) => {
      chunks.onChunkReady(frame.dimensionId, frame.x, frame.y, performance.now());
    }),
    onEvent("portal-update", (frame) => {
      applyPortalUpdate(frame, performance.now());
    }),
    onEvent("entity-changed", (frame) => {
      // 变更 ID 通道：位置/朝向变化的实体 + 详情变更的实体/建筑，全部排进批量拉取
      // （queueEntityChangedFetch）。removed 列表走与 remove 变更行同款的离场清理。
      applyRemovals(frame.removed, performance.now());
      queueEntityChangedFetch(frame.ids);
    }),
    onEvent("bullets", (frame) => {
      // 子弹全量帧：按 id 覆盖该维度存活子弹（不在帧里的旧行清掉），渲染层按上一帧→本帧样本平滑滑动
      applyBullets(frame, performance.now());
    }),
    onEvent("order-update", (frame) => {
      const now = performance.now();
      applyOrderUpdate(frame, now);
      // 三种宿主（实体自身/建造臂/工厂队列）的 dropped 都提示：此前只看实体自身队列
      // 订单失败（dropped）：面板状态显示「失败」+ debug 模式警告 toast 一次（诊断
      // 信息归 debug 通道，normal 模式安静；同一实体连续 dropped 帧去重防刷屏）
      if (frame.state === "dropped") {
        if (!droppedToasted.has(frame.hostId)) {
          droppedToasted.add(frame.hostId);
          debugToast(t("oc.game.orderDropped"));
        }
      } else {
        droppedToasted.delete(frame.hostId);
      }
    }),
  );
}

/* ---------- 实体 REST 高频轮询（实体信息的主通道） ----------
 * REST 按 250ms 拉取相机所在区块的实体（瓦片坐标语义、服务端按含它的区块返回），入表走
 * interp 的直写策略。位置的高频更新由 WS entity-changed → 批量拉取承担（每 100ms 一个
 * 周期，见下方 ID 通道）；本轮询负责 set 语义的全量校验与视野内实体的首次带入。
 * 删除是双通道：WS entity-changed 的 removed 列表 + 本轮响应的 set 语义对账（见
 * pollEntities），任一通道单独就能把消失的实体清掉；失败静默下一轮再试。 */
const ENTITY_POLL_INTERVAL_MS = 250;

function viewportChunks(): Array<{ x: number; y: number }> {
  /* 游戏区固定盖在 TopNav(48px) + 左轨(56px) 之外的视口里 */
  const width = window.innerWidth - 56;
  const height = window.innerHeight - 48;
  const x0 = Math.floor(gameCamera.screenToWorldX(0, width) / CHUNK_TILES);
  const x1 = Math.floor(gameCamera.screenToWorldX(width, width) / CHUNK_TILES);
  const y0 = Math.floor(gameCamera.screenToWorldY(0, height) / CHUNK_TILES);
  const y1 = Math.floor(gameCamera.screenToWorldY(height, height) / CHUNK_TILES);
  const chunks: Array<{ x: number; y: number }> = [];
  // 上限 3×3：视野内每个区块各拉一次，实体只属于它所在的区块，不会重复入表
  for (let cy = Math.max(y0, y1 - 2); cy <= y1; cy++) {
    for (let cx = Math.max(x0, x1 - 2); cx <= x1; cx++) {
      chunks.push({ x: cx * CHUNK_TILES + CHUNK_TILES / 2, y: cy * CHUNK_TILES + CHUNK_TILES / 2 });
    }
  }
  return chunks;
}

/** 单次实体请求的时延上限（毫秒）：超过它说明服务端刚才卡了一下，这份快照在
 * 响应时刻已是几秒前的旧位置，入表会把显示位置拽回去（新快照先到、旧快照后到）。
 * 丢掉这一轮，下一轮 250ms 后自然会拿到新的。批量拉取（flushEntityChangedFetch）同用。 */
const ENTITY_POLL_MAX_LATENCY_MS = 800;

/** sweep 判定的位置安全边界（瓦）：本地位置最多落后服务端一个拉取周期的步长 */
const SWEEP_MARGIN_TILES = 3;

type PollResult = PromiseSettledResult<{
  chunk: { x: number; y: number };
  list: Awaited<ReturnType<typeof getEntities>>;
}>;

/** 区块坐标键（与 pollRound.covered / coveredChunks 同一命名空间） */
function chunkKey(cx: number, cy: number): string {
  return `${cx},${cy}`;
}

/** 一轮在途的实体轮询：covered = 本轮请求的区块键；done = 已成功带回行的区块键 */
interface PollRound {
  covered: Set<string>;
  done: Set<string>;
}
/** 在途的实体轮询轮次；null = 当前没有 */
let pollRound: PollRound | null = null;

/** 实体/建筑所在区块键；未知 id = null */
function chunkKeyOf(id: number): string | null {
  const subject = entities.get(id) ?? buildings.get(id);
  if (subject === undefined) return null;
  return chunkKey(
    Math.floor(subject.x / CHUNK_TILES),
    Math.floor(subject.y / CHUNK_TILES),
  );
}

/** 轮询收尾：被成功带回行的区块里的积压 id 已由本轮刷新，清掉；其余交给批量拉取 */
function settlePollRound(round: PollRound): void {
  if (pollRound !== round) return;
  pollRound = null;
  for (const id of pendingChangedIds) {
    const key = chunkKeyOf(id);
    if (key !== null && round.done.has(key)) pendingChangedIds.delete(id);
  }
  void flushEntityChangedFetch();
}

async function pollEntities(): Promise<void> {
  if (!session.isLoggedIn) return;
  // 视野里的每个区块都要对账：只拉相机中心那一块时，隔壁区块的单位只靠低频 WS 帧，
  // 走起来一顿一顿，和中心区块的单位不同步
  const dimension = currentDimensionId.value;
  const issuedAt = performance.now();
  const chunksThisRound = viewportChunks();
  // 本轮在途登记：期间到达的 entity-changed id 若落在本轮区块内就不再单独拉（合并请求，
  // 避免同一 id 同时被两条通道拉）；轮询带回后由 settlePollRound 清掉这批积压 id
  const round: PollRound = {
    covered: new Set(
      chunksThisRound.map((chunk) =>
        chunkKey(Math.floor(chunk.x / CHUNK_TILES), Math.floor(chunk.y / CHUNK_TILES)),
      )
    ),
    done: new Set(),
  };
  pollRound = round;
  let results: PollResult[];
  try {
    results = await Promise.allSettled(
      chunksThisRound.map(async (chunk) => {
        const list = await getEntities(dimension, chunk.x, chunk.y);
        if (performance.now() - issuedAt > ENTITY_POLL_MAX_LATENCY_MS) {
          throw new Error("stale entity snapshot");
        }
        return { chunk, list };
      })
    );
  } finally {
    // 无论成败都收尾：失败的本轮没有 done 区块，积压 id 原样留给批量拉取
    settlePollRound(round);
  }
  const now = performance.now();
  // 等待期间切了维度：这轮响应对旧维度有效，入表无害（行带 dimensionId），但 sweep 只
  // 对发起时的维度做
  const sweeping = currentDimensionId.value === dimension;
  // #1 周期校验 = set 语义：每个 fulfilled 响应就是该区块此刻的实体集合权威快照。本轮
  // 所有 fulfilled 区块的并集之外、且位置完全被这些区块覆盖的已知实体 = 已消失（击杀），
  // 本地直接移除（removeEntityEverywhere：选中集/插值器/订单缓存一并清），不依赖 WS。
  // 某区块响应失败或被 800ms 时延守卫丢弃时不进集合：贴着它的实体不判定，下一轮再对齐。
  const roundUnion = new Set<number>();
  const coveredChunks = new Set<string>();
  for (const result of results) {
    if (result.status !== "fulfilled") continue;
    for (const item of result.value.list) roundUnion.add(item.id);
    const key = chunkKey(
      Math.floor(result.value.chunk.x / CHUNK_TILES),
      Math.floor(result.value.chunk.y / CHUNK_TILES),
    );
    coveredChunks.add(key);
    round.done.add(key);
    ingestEntities(result.value.list, now, issuedAt);
  }
  if (sweeping) {
    for (const [id, entity] of entities) {
      if (entity.dimensionId !== dimension || roundUnion.has(id)) continue;
      // 安全边界：本地位置可落后服务端最多一个拉取周期（约 1~2 tick 的步长，取 3 瓦），
      // 以它为中心向外扩这么多，触到的区块必须全部在本轮集合里才可判定——否则实体
      // 可能刚跨进未查询的邻区，不能删
      const cx0 = Math.floor((entity.x - SWEEP_MARGIN_TILES) / CHUNK_TILES);
      const cx1 = Math.floor((entity.x + SWEEP_MARGIN_TILES) / CHUNK_TILES);
      const cy0 = Math.floor((entity.y - SWEEP_MARGIN_TILES) / CHUNK_TILES);
      const cy1 = Math.floor((entity.y + SWEEP_MARGIN_TILES) / CHUNK_TILES);
      let covered = true;
      for (let cy = cy0; cy <= cy1 && covered; cy++) {
        for (let cx = cx0; cx <= cx1; cx++) {
          if (!coveredChunks.has(chunkKey(cx, cy))) {
            covered = false;
            break;
          }
        }
      }
      if (covered) removeEntityEverywhere(id, now);
    }
  }
  // 选中实体的订单快照固定周期校验：路线虚线的数据源。WS order-update 帧断连窗口
  // 会丢，这里的无条件重拉（无 TTL，在途去重）保证下一轮 250ms 必有确认快照。
  // #8 建造光束的数据源也是订单快照：视野内所有带建造者组件的单位都校验（不要求选中），
  // 否则只有在选中建造者时才看得见光束和施工态建筑
  const builderIds: number[] = [];
  for (const [id, entity] of entities) {
    if (entity.dimensionId === dimension && entity.builder !== null) builderIds.push(id);
  }
  // 选中集里的实体与建筑都校验（传送门没有订单队列，不发）：建筑 id 在只解析实体的旧服务端
  // 上会 404，refresh 失败是静默的且不清已有快照；组件队列（工厂/建造臂）没有 REST 来源，
  // 由 hostKind=factory/builder 的帧喂 componentOrderSnapshots
  const selectedHostIds = selectedIds.value.filter((id) => entities.has(id) || buildings.has(id));
  ordersCache.refreshFor([...selectedHostIds, ...builderIds]);
  // 组件队列同样每轮 set 校验（与帧同键）：实体宿主的建造臂按宿主实体 id 落表，工厂按
  // 工厂组件 id。建造臂速度 5 时一栋建筑 1~2 tick 完工，结束帧一丢快照就永远停在
  // running——光束不消失；工厂队列同理会让面板停在旧进度
  for (const id of builderIds) {
    const builder = entities.get(id)?.builder;
    if (builder !== null && builder !== undefined) ordersCache.refreshComponent(id, builder.id, id);
  }
  for (const id of selectedHostIds) {
    const factory = entities.get(id)?.factory ?? buildings.get(id)?.factory;
    if (factory !== null && factory !== undefined) ordersCache.refreshComponent(id, factory.id, factory.id);
  }
}

/* ---------- entity-changed ID 通道的拉取调度 ----------
 * 帧上的 ids（位置/朝向变化的实体 + 详情变更的实体与建筑，共用 id 空间）排进 pendingChangedIds，
 * 由 flushEntityChangedFetch 合并成**一个**批量请求（getEntitiesByIds，上限
 * ENTITY_CHANGED_BATCH_CAP，积压更多则顺序分批）。**不做已知性过滤**：视野外的移动/建造/
 * 训练同样按 id 拉，入表时 applyChange 按行形态分流（建筑行带 width/height 落 buildings 表）。
 * 与 250ms 轮询的合并：轮询在途时，落在本轮区块内的 id 暂不单独拉——轮询成功带回后清掉
 * 这批积压（settlePollRound），失败则原样留给批量拉取。同一时刻最多一个批量请求在途，
 * 期间新到的 id 只入队（天然按 id 去重，不重复拉）。失败把本批 id 放回队列等下一次触发
 * （新帧或下一轮轮询收尾）。 */
let entityFetchInFlight = false;
const pendingChangedIds = new Set<number>();

function queueEntityChangedFetch(ids: number[]): void {
  for (const id of ids) pendingChangedIds.add(id);
  void flushEntityChangedFetch();
}

async function flushEntityChangedFetch(): Promise<void> {
  if (entityFetchInFlight || pendingChangedIds.size === 0) return;
  entityFetchInFlight = true;
  try {
    // 一次在途里把积压按上限顺序分批拉完，不让后到的帧插队造成新旧乱序
    while (pendingChangedIds.size > 0) {
      const round = pollRound;
      const batch: number[] = [];
      for (const id of pendingChangedIds) {
        if (batch.length >= ENTITY_CHANGED_BATCH_CAP) break;
        const key = chunkKeyOf(id);
        if (round !== null && key !== null && round.covered.has(key)) continue; // 本轮轮询会带回
        batch.push(id);
        pendingChangedIds.delete(id);
      }
      if (batch.length === 0) return; // 全部在途于轮询：等 settlePollRound 再 flush
      const issuedAt = performance.now();
      try {
        const list = await getEntitiesByIds(batch);
        // 与轮询同款的时延守卫：过期的行入表会把显示位置拽回去，丢弃（下一帧会重报）
        if (performance.now() - issuedAt <= ENTITY_POLL_MAX_LATENCY_MS) {
          ingestEntities(list, performance.now(), issuedAt);
        }
      } catch {
        // 网络失败：放回队列，等下一次触发重试（帧或轮询收尾都会再 flush）
        for (const id of batch) pendingChangedIds.add(id);
        return;
      }
    }
  } finally {
    entityFetchInFlight = false;
  }
}

/* ---------- 角色维度跟随（轻量轮询 /player/entity） ----------
 * WS 只订阅当前维度：角色过门后它在新维度的实体帧根本收不到，画面会永远停在门口
 * （服务端人早已过去）。每秒查一次角色所在维度，变了就切视角跟过去，并把角色重新
 * 选中（切维度会清选择集，不补选的话玩家回来就「操纵不了工程师」）。只在维度变化时
 * 跟随，玩家用维度面板去看别处不会被拽回来。 */
const AVATAR_POLL_INTERVAL_MS = 1000;
let avatarPollTimer: number | null = null;
/** 上次看到的角色维度 id；null = 尚未建立基线（进世界后第一次轮询只记录不跟随） */
let avatarDimensionId: number | null = null;
/** 跟随切维度后置位：角色实体在新维度出现时补选一次 */
let avatarReselect = false;

/** 契约的 dimension 是字符串：优先按维度名对上 bootstrap 列表，纯数字字符串再按 id 兜底 */
function resolveDimensionId(name: string): number | null {
  const dimensions = worldBootstrap.value?.dimensions ?? [];
  return (
    (dimensions.find((dimension) => dimension.name === name) ??
      dimensions.find((dimension) => String(dimension.id) === name))?.id ??
    null
  );
}

async function pollAvatar(): Promise<void> {
  if (!session.isLoggedIn) return;
  // 创造模式状态顺带校准（廉价只读；模块内 5s 节流 + 在途去重，失败静默下一轮再试）
  void refreshCreativeStatus();
  try {
    const target = resolveDimensionId((await getPlayerEntity()).dimension);
    if (target === null) return;
    const previous = avatarDimensionId;
    avatarDimensionId = target;
    if (previous !== null && previous !== target) {
      switchDimension(target);
      pendingCenter.value = true;
      avatarReselect = true;
    }
    if (avatarReselect && playerId.value !== null && entities.has(playerId.value)) {
      avatarReselect = false;
      selectOnly([playerId.value]);
    }
  } catch {
    /* 404（avatar 尚未生成）/ 网络错误：静默，下一轮再试 */
  }
}

/* ---------- 引导 ---------- */
async function boot(): Promise<void> {
  try {
    worldBootstrap.value = await getBootstrap();
  } catch (error) {
    showError(error);
    return;
  }
  if (!session.isLoggedIn) return;
  await enterWorld();
}

async function enterWorld(): Promise<void> {
  try {
    const player = await getPlayer(); // 首次调用触发服务端生成 avatar
    if (player.currentDimensionId !== null) {
      currentDimensionId.value = player.currentDimensionId;
    }
    // 档案 id 是 OSA 用户 id，不是实体 id：相机居中按 avatar 实体 id 查实体表，必须另取
    // /player/entity 的 entityId（刚触发生成时可能瞬时 404，留空等实体帧）
    let located: Awaited<ReturnType<typeof getPlayerEntity>> | null = null;
    try {
      located = await getPlayerEntity();
      playerId.value = located.entityId;
    } catch {
      playerId.value = null;
    }
    // 视角跟着玩家走：avatar 在另一个维度（上局停在地狱）时直接切过去，否则相机停在
    // 默认维度的原点，离玩家的基地和部队都很远
    if (located !== null) {
      const dimensions = worldBootstrap.value?.dimensions ?? [];
      const target =
        dimensions.find((dimension) => dimension.name === located?.dimension) ??
        dimensions.find((dimension) => String(dimension.id) === located?.dimension);
      if (target !== undefined) currentDimensionId.value = target.id;
    }
  } catch (error) {
    showError(error);
  }
  wireEvents();
  ensureEventBus(() => (session.isLoggedIn ? eventBusUrl(session.jwt) : null));
  subscribe(currentDimensionId.value);
  avatarDimensionId = currentDimensionId.value; // 视角基线 = 角色所在维度
  pendingCenter.value = true; // 相机居中 spawn
  // 内容语言包 + 注册表按当前 locale 拉取（displayName 由服务端按 lang 解析）
  registry.setRegistryLang(contentLang());
  void loadContentTexts(contentLang()).catch(() => {
    /* 语言包拉取失败静默：显示路径回退注册名键本身 */
  });
  registry.ensureAll();
  ensureWaypointsLoaded(); // 路标（纯客户端 localStorage）按当前账号载入内存
  void refreshCreativeStatus(true); // 创造模式状态（进世界强制一次；此后跟随轮询慢节流刷新）
  startPingLoop();
}

/* ---------- 生命周期 ---------- */
onMounted(() => {
  void boot();
  startCloseGuard();
  entityPollTimer = window.setInterval(
    () => void pollEntities(),
    ENTITY_POLL_INTERVAL_MS,
  );
  avatarPollTimer = window.setInterval(
    () => void pollAvatar(),
    AVATAR_POLL_INTERVAL_MS,
  );
});

onActivated(() => {
  // KeepAlive 回页：已登录则确保通道与采样在跑
  if (session.isLoggedIn) {
    wireEvents();
    ensureEventBus(() => (session.isLoggedIn ? eventBusUrl(session.jwt) : null));
    subscribe(currentDimensionId.value);
    startPingLoop();
    startCloseGuard();
  }
});

onDeactivated(() => {
  stopPingLoop();
  stopCloseGuard();
});

onUnmounted(() => {
  stopPingLoop();
  stopCloseGuard();
  if (avatarPollTimer !== null) {
    window.clearInterval(avatarPollTimer);
    avatarPollTimer = null;
  }
  if (entityPollTimer !== null) {
    window.clearInterval(entityPollTimer);
    entityPollTimer = null;
  }
  for (const unsubscribe of unsubscribers) unsubscribe();
  wired = false;
  // 页面彻底卸载才断开（KeepAlive 离页保持连接，回来即续用）
  disconnectEventBus();
});

/* 维度切换（含 WorldTools 面板）→ 丢弃旧维度地形缓存 + 重发订阅帧 + 创造状态强制校准 */
watch(currentDimensionId, (dimensionId) => {
  chunks.reset();
  subscribe(dimensionId);
  void refreshCreativeStatus(true);
});

/* 登录态翻转：登录 = 进入世界；登出 = 断开 + 清空世界 */
watch(
  () => session.isLoggedIn,
  (loggedIn) => {
    if (loggedIn) {
      void enterWorld();
      return;
    }
    disconnectEventBus();
    resetWorld();
    chunks.reset();
    ordersCache.reset();
    resetCreative(); // 创造模式态（enabled/entityId/放置模式）一并清空
    avatarDimensionId = null; // 重新进世界时重新建立维度基线
    avatarReselect = false;
    droppedToasted.clear(); // 登出清空失败警告去重表，重新登录后同一实体重新武装
    resetContentTexts();
    registry.reset();
    textures.reset();
    resetWaypoints(); // 路标只清内存态：盘上各账号的数据保留，重新登录按账号重读
    worldBootstrap.value = null;
  },
);

/* locale 切换：重拉服务端语言包，注册表缓存清掉后按新语言重取 displayName */
watch(locale, () => {
  const lang = contentLang();
  registry.setRegistryLang(lang);
  void loadContentTexts(lang).catch(() => {
    /* 语言包拉取失败静默：显示路径回退注册名键本身 */
  });
  registry.ensureAll();
});

const wsStatusKey = computed(() => `oc.log.ws.${eventBusStatusRef.value}`);

/** 建造模式提示里的配方显示名（registry displayName 优先，回退注册键） */
const placingLabel = computed(() => {
  const recipe = buildPlacing.value;
  if (recipe === null) return "";
  const entry = registry.entryOf(recipe);
  return entry === null ? recipe : registry.displayNameOf(entry);
});

/** 创造放置提示里的条目显示名（同上，entity/building 两张注册表都查得到） */
const creativePlacingLabel = computed(() => {
  const placing = creativePlacing.value;
  if (placing === null) return "";
  const entry = registry.entryOf(placing.name);
  return entry === null ? placing.name : registry.displayNameOf(entry);
});
</script>

<template>
  <div class="oc-game">
    <GameCanvas />
    <FollowBadge />
    <!-- 建造模式提示：从面板迁出，固定右上角（雷达上方，雷达在提示期间下移让位） -->
    <p v-if="buildPlacing !== null" class="oc-game-place-hint">
      {{ t("oc.game.panel.placeHint", { recipe: placingLabel }) }}
    </p>
    <!-- 创造放置提示（与建造模式互斥，两者不会同时出现，共用同一样式） -->
    <p v-if="creativePlacing !== null" class="oc-game-place-hint">
      {{
        creativePlacing.kind === "building"
          ? t("oc.game.creative.buildingHint", { name: creativePlacingLabel })
          : t("oc.game.creative.unitHint", {
              name: creativePlacingLabel,
              count: creativePlacing.count,
            })
      }}
    </p>
    <!-- 创造模式角标：化身是创造体时左上角常驻提示（低调但不遮挡视野） -->
    <p v-if="creativeEnabled" class="oc-game-creative-badge">
      <i class="fa-solid fa-wand-magic-sparkles"></i>
      {{ t("oc.game.creative.badge") }}
    </p>
    <DebugOverlay />
    <PlayerLocator />
    <RadarBox />
    <TravelMap />
    <SelectionList />
    <WorldTools />
    <SelectionPanel />
    <!-- WS 状态角标（右下，仅非连接态渲染：连接正常是常态，不常驻遮挡地图） -->
    <p v-if="eventBusStatusRef !== 'open'" class="oc-game-ws" :data-state="eventBusStatusRef">
      <i class="fa-solid fa-tower-broadcast"></i>
      {{ t(wsStatusKey) }}
    </p>
  </div>
</template>

<style scoped>
/* 全屏游戏视图：盖在 page-area（TopNav 48px + 左轨 56px 之外）上，导航框架保留可见 */
.oc-game {
  position: fixed;
  top: 48px;
  left: 56px;
  right: 0;
  bottom: 0;
  z-index: 10;
  background-color: var(--oc-bg);
  overflow: hidden;
}

.oc-game-place-hint {
  position: absolute;
  top: 8px;
  right: 8px;
  z-index: 16;
  margin: 0;
  padding: 6px 10px;
  border: 1px solid var(--oc-border);
  border-radius: 8px;
  background-color: rgb(16 16 16 / 70%);
  color: var(--oc-warn-text);
  font-size: 12px;
  max-width: 320px;
}

/* 创造模式角标（顶栏居中：左上角是调试浮层、右上角是雷达/放置提示，居中不碰撞） */
.oc-game-creative-badge {
  position: absolute;
  top: 8px;
  left: 50%;
  transform: translateX(-50%);
  z-index: 16;
  margin: 0;
  padding: 3px 10px;
  border: 1px solid var(--oc-accent);
  border-radius: 999px;
  background-color: rgb(16 16 16 / 70%);
  color: var(--oc-accent);
  font-size: 11px;
  pointer-events: none;
}

.oc-game-creative-badge i {
  margin-right: 4px;
}

.oc-game-ws {
  position: absolute;
  right: 12px;
  bottom: 12px;
  z-index: 15;
  margin: 0;
  padding: 3px 10px;
  border: 1px solid var(--oc-border);
  border-radius: 999px;
  background-color: rgb(16 16 16 / 70%);
  color: var(--oc-text-dim);
  font-size: 11px;
  pointer-events: none;
}

.oc-game-ws[data-state="closed"] {
  color: var(--oc-warn-text);
}
</style>
