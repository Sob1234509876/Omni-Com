<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import ChunkCanvas from "../components/ChunkCanvas.vue";
import CommandConsole from "../components/CommandConsole.vue";
import EntityTable from "../components/EntityTable.vue";
import InstructionPanel from "../components/InstructionPanel.vue";
import {
  getBootstrap,
  getChunk,
  getEntities,
  getInstructions,
  getPlayer,
  sendCommand,
} from "../api/oc";
import type {
  OcBootstrap,
  OcChunkView,
  OcCommandPayload,
  OcEntityChangeLine,
  OcEventFrame,
  OcEventLogItem,
  OcInstruction,
  OcLiveObject,
  OcOrderUpdateFrame,
} from "../api/types";

import {
  buildingToLive,
  changeToLive,
  entityToLive,
} from "../api/types";
import {
  connectEventBus,
  disconnectEventBus,
  eventBusStatusRef,
  eventBusUrl,
  onAny,
  onEvent,
  subscribe,
} from "../composables/event-bus";
import { showError, showInfo } from "../errors";
import { useOcSessionStore } from "../stores/session";
import UiButton from "../../../shared/components/UiButton.vue";
import UiCard from "../../../shared/components/UiCard.vue";
import UiInput from "../../../shared/components/UiInput.vue";

/**
 * OC 调试台（临时页面）：世界信息 → 进入世界 → 区块画布 / 实体表 / 指令面板 /
 * 命令控制台 / 事件日志。正式测试插件待设计，界面从简、逻辑直给。
 */
const { t } = useI18n();
const session = useOcSessionStore();

/* ---------- 世界信息 ---------- */
const bootstrap = ref<OcBootstrap | null>(null);
const entered = ref(false);
const loadingWorld = ref(false);

async function loadWorld(): Promise<void> {
  loadingWorld.value = true;
  try {
    bootstrap.value = await getBootstrap();
    const first = bootstrap.value.dimensions[0];
    if (first !== undefined && chunkDimension.value === "") {
      chunkDimension.value = String(first.id);
    }
  } finally {
    loadingWorld.value = false;
  }
}

/* ---------- 区块视图 ---------- */
const CHUNK_TILES = 64;
const chunk = ref<OcChunkView | null>(null);
const chunkDimension = ref("0");
const chunkX = ref("0");
const chunkY = ref("0");
const loadingChunk = ref(false);

/** 画布叠加对象：区块快照打底，WS 实时对象（按维度 + 区块包围盒过滤）覆盖 */
const chunkObjects = computed<OcLiveObject[]>(() => {
  const view = chunk.value;
  if (view === null) return [];
  const merged = new Map<number, OcLiveObject>();
  for (const entity of view.entities) merged.set(entity.id, entityToLive(entity));
  for (const building of view.buildings)
    merged.set(building.id, buildingToLive(building));
  const minX = view.x * CHUNK_TILES;
  const minY = view.y * CHUNK_TILES;
  for (const object of entityMap.value.values()) {
    if (object.dimensionId !== view.dimensionId) continue;
    if (
      object.x >= minX &&
      object.x < minX + CHUNK_TILES &&
      object.y >= minY &&
      object.y < minY + CHUNK_TILES
    ) {
      merged.set(object.id, object);
    }
  }
  return Array.from(merged.values());
});

async function loadChunk(): Promise<void> {
  const dimensionId = Number(chunkDimension.value);
  const x = Number(chunkX.value);
  const y = Number(chunkY.value);
  if (
    !Number.isInteger(dimensionId) ||
    !Number.isInteger(x) ||
    !Number.isInteger(y)
  ) {
    showInfo(t("oc.chunk.noChunk"));
    return;
  }
  loadingChunk.value = true;
  try {
    chunk.value = await getChunk(dimensionId, x, y);
    // 区块实体并入本地实时表（WS add/set/remove 在此基础上继续维护）
    for (const entity of await getEntities(dimensionId, x, y)) {
      entityMap.value.set(entity.id, entityToLive(entity));
    }
    entityMap.value = new Map(entityMap.value);
  } finally {
    loadingChunk.value = false;
  }
}

/* ---------- 实体列表（WS 实时表） ---------- */
const entityMap = ref(new Map<number, OcLiveObject>());
const selectedId = ref<number | null>(null);

/** 实体当前订单进度（order-update 帧 hostKind=entity 时按 hostId 收录；取最小实现） */
const orderProgress = ref(new Map<number, OcOrderUpdateFrame>());

const entityList = computed<OcLiveObject[]>(() =>
  Array.from(entityMap.value.values()).sort((a, b) => a.id - b.id),
);

function applyOrderUpdate(frame: OcOrderUpdateFrame): void {
  if (frame.hostKind !== "entity") return;
  orderProgress.value = new Map(orderProgress.value).set(frame.hostId, frame);
}

function applyChange(line: OcEntityChangeLine): void {
  const object = changeToLive(line);
  if (line.kind === "remove") {
    entityMap.value.delete(object.id);
  } else {
    entityMap.value.set(object.id, object);
  }
  // ref(Map) 的键值变更不触发响应，整表克隆替换
  entityMap.value = new Map(entityMap.value);
}

/* ---------- 指令面板 ---------- */
const instructions = ref<OcInstruction[]>([]);

async function refreshInstructions(): Promise<void> {
  instructions.value = await getInstructions();
}

async function onInstructionCreate(payload: OcCommandPayload): Promise<void> {
  const command = await sendCommand("INSTRUCTION_SET", payload);
  showInfo(t("oc.command.echoed", { id: command.id }));
  await refreshInstructions();
}

async function onInstructionCancel(name: string): Promise<void> {
  await sendCommand("INSTRUCTION_CANCEL", { instructionName: name });
  showInfo(t("oc.instruction.cancelled"));
  await refreshInstructions();
}

/* ---------- 命令控制台 ---------- */
async function onCommand(
  type: string,
  payload: OcCommandPayload,
): Promise<void> {
  const command = await sendCommand(type, payload);
  showInfo(t("oc.command.echoed", { id: command.id }));
  if (type === "INSTRUCTION_SET" || type === "INSTRUCTION_CANCEL") {
    await refreshInstructions();
  }
}

/* ---------- 事件日志 ---------- */
const MAX_LOG_ITEMS = 50;
const logs = ref<OcEventLogItem[]>([]);

function pushLog(frame: OcEventFrame): void {
  let summary = "";
  switch (frame.event) {
    case "entity-update":
      summary = `${frame.changes.length} @ tick ${frame.tick}`;
      break;
    case "chunk":
      summary = `dim ${frame.dimensionId} chunk (${frame.x}, ${frame.y})`;
      break;
    case "instruction-update":
      summary = `${frame.name} → ${frame.state}`;
      break;
    case "order-update": {
      const type = frame.current === null ? "idle" : frame.current.type;
      summary = `#${frame.hostId} ${type} → ${frame.state} (${(frame.fraction * 100).toFixed(0)}%)`;
      break;
    }
  }
  logs.value = [
    { time: new Date().toLocaleTimeString(), event: frame.event, summary },
    ...logs.value,
  ].slice(0, MAX_LOG_ITEMS);
}

/* ---------- WS 事件总线接线 ---------- */
const unsubscribers: Array<() => void> = [];

function wireEvents(): void {
  unsubscribers.push(
    onAny((frame) => pushLog(frame)),
    onEvent("entity-update", (frame) => {
      for (const line of frame.changes) applyChange(line);
    }),
    onEvent("instruction-update", () => {
      refreshInstructions().catch(showError);
    }),
    onEvent("order-update", (frame) => {
      applyOrderUpdate(frame);
    }),
  );
}

/** 已连接则只补发订阅帧，避免重复开第二条连接 */
function ensureConnected(): void {
  const status = eventBusStatusRef.value;
  if (status === "open" || status === "connecting") {
    subscribe(0);
    return;
  }
  connectEventBus(() => {
    if (!session.isLoggedIn) return null;
    return eventBusUrl(session.jwt);
  });
  subscribe(0);
}

/** 进入世界：getPlayer 触发服务端 avatar 生成 + 连事件通道 + 订阅维度 0 */
async function enterWorld(): Promise<void> {
  await getPlayer();
  entered.value = true;
  ensureConnected();
  await refreshInstructions();
}

const wsStatusText = computed(() => t(`oc.log.ws.${eventBusStatusRef.value}`));

/* ---------- 生命周期 ---------- */
onMounted(() => {
  wireEvents();
  loadWorld().catch(showError);
});

onUnmounted(() => {
  for (const unsubscribe of unsubscribers) unsubscribe();
  disconnectEventBus();
});

watch(
  () => session.isLoggedIn,
  (loggedIn) => {
    if (!loggedIn) {
      entered.value = false;
      entityMap.value = new Map();
      orderProgress.value = new Map();
      chunk.value = null;
      instructions.value = [];
      disconnectEventBus();
    }
  },
);
</script>

<template>
  <div class="oc-page">
    <UiCard :title="t('oc.temp.title')" class="oc-page-note">
      <p class="oc-page-note-text">{{ t("oc.temp.note") }}</p>
    </UiCard>

    <UiCard :title="t('oc.world.title')">
      <div class="oc-page-section">
        <p v-if="bootstrap === null" class="oc-page-dim">
          {{ t("oc.world.noData") }}
        </p>
        <template v-else>
          <p v-if="bootstrap.world !== null" class="oc-page-dim">
            {{ t("oc.world.worldId") }}: {{ bootstrap.world.id }} ·
            {{ t("oc.world.seed") }}: {{ bootstrap.world.seed }} ·
            {{ t("oc.world.contentVersion") }}: {{ bootstrap.world.contentVersion }} ·
            {{ t("oc.world.creationTime") }}:
            {{ new Date(bootstrap.world.creationTime).toLocaleString() }}
          </p>
          <table class="oc-page-table">
            <thead>
              <tr>
                <th>{{ t("oc.world.dimensionId") }}</th>
                <th>{{ t("oc.world.dimensionName") }}</th>
                <th>{{ t("oc.world.dimensionSeed") }}</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="dimension in bootstrap.dimensions" :key="dimension.id">
                <td>{{ dimension.id }}</td>
                <td>{{ dimension.name }}</td>
                <td>{{ dimension.seed }}</td>
              </tr>
            </tbody>
          </table>
        </template>
        <div class="oc-page-actions">
          <UiButton :disabled="loadingWorld" @click="loadWorld().catch(showError)">
            {{ bootstrap === null ? t("oc.world.load") : t("oc.world.reload") }}
          </UiButton>
          <UiButton
            variant="primary"
            :disabled="!session.isLoggedIn"
            @click="enterWorld().catch(showError)"
          >
            {{ t("oc.world.enter") }}
          </UiButton>
        </div>
        <p class="oc-page-dim">
          {{
            entered
              ? t("oc.world.entered")
              : t("oc.world.notEntered")
          }}
          · {{ wsStatusText }}
        </p>
      </div>
    </UiCard>

    <UiCard :title="t('oc.chunk.title')">
      <div class="oc-page-section">
        <div class="oc-page-row">
          <label class="oc-page-field">
            <span class="oc-page-field-label">{{ t("oc.chunk.dimension") }}</span>
            <select v-model="chunkDimension" class="oc-page-input">
              <option
                v-for="dimension in bootstrap?.dimensions ?? []"
                :key="dimension.id"
                :value="String(dimension.id)"
              >
                {{ dimension.id }} · {{ dimension.name }}
              </option>
            </select>
          </label>
          <UiInput v-model="chunkX" :label="t('oc.chunk.chunkX')" />
          <UiInput v-model="chunkY" :label="t('oc.chunk.chunkY')" />
          <UiButton :disabled="loadingChunk" @click="loadChunk().catch(showError)">
            {{ loadingChunk ? t("oc.chunk.loading") : t("oc.chunk.load") }}
          </UiButton>
        </div>
        <ChunkCanvas
          :chunk="chunk"
          :objects="chunkObjects"
          :selected-id="selectedId"
          @select="selectedId = $event"
        />
        <p class="oc-page-dim">{{ t("oc.chunk.clickToSelect") }}</p>
        <p class="oc-page-dim">
          {{ t("oc.chunk.selectedEntity") }}/{{ t("oc.chunk.selectedBuilding") }}:
          {{ selectedId ?? t("oc.chunk.none") }}
        </p>
      </div>
    </UiCard>

    <UiCard :title="t('oc.entity.title')">
      <div class="oc-page-section">
        <EntityTable
          :entities="entityList"
          :orders="orderProgress"
          :selected-id="selectedId"
          @select="selectedId = $event"
        />
      </div>
    </UiCard>

    <UiCard :title="t('oc.instruction.title')">
      <div class="oc-page-section">
        <InstructionPanel
          :instructions="instructions"
          @create="onInstructionCreate($event).catch(showError)"
          @cancel="onInstructionCancel($event).catch(showError)"
          @refresh="refreshInstructions().catch(showError)"
        />
      </div>
    </UiCard>

    <UiCard :title="t('oc.command.title')">
      <div class="oc-page-section">
        <CommandConsole
          @submit="
            (type, payload) => onCommand(type, payload).catch(showError)
          "
        />
      </div>
    </UiCard>

    <UiCard :title="t('oc.log.title')">
      <div class="oc-page-section">
        <div class="oc-page-actions">
          <UiButton @click="logs = []">{{ t("oc.log.clear") }}</UiButton>
        </div>
        <p v-if="logs.length === 0" class="oc-page-dim">
          {{ t("oc.log.empty") }}
        </p>
        <table v-else class="oc-page-table">
          <thead>
            <tr>
              <th>{{ t("oc.log.time") }}</th>
              <th>{{ t("oc.log.event") }}</th>
              <th>{{ t("oc.log.summary") }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(log, index) in logs" :key="`${log.time}-${index}`">
              <td>{{ log.time }}</td>
              <td>{{ log.event }}</td>
              <td>{{ log.summary }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </UiCard>
  </div>
</template>

<style scoped>
/* 调试台页面从简：卡片统一加宽、纵向堆叠 */
.oc-page {
  display: flex;
  flex-direction: column;
  gap: var(--oc-space-sm);
  align-items: center;
  padding: var(--oc-space-sm);
  overflow-y: auto;
  max-height: 100vh;
}

.oc-page :deep(.ui-card) {
  width: min(720px, calc(100vw - 64px));
  padding: var(--oc-space-sm);
}

.oc-page-note-text {
  margin: 0;
  color: var(--oc-warn-text);
  font-size: 13px;
  text-align: center;
}

.oc-page-section {
  display: flex;
  flex-direction: column;
  gap: 12px;
  align-items: center;
}

.oc-page-row {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: end;
  justify-content: center;
  width: 100%;
}

.oc-page-field {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.oc-page-field-label {
  color: var(--oc-text-dim);
  font-size: 12px;
}

.oc-page-input {
  height: 32px;
  padding: 0 8px;
  border: 1px solid var(--oc-border);
  border-radius: 6px;
  background-color: var(--oc-field);
  color: var(--oc-text);
  font-family: inherit;
  font-size: 14px;
}

.oc-page-input:focus-visible {
  outline: none;
  border-color: var(--oc-accent);
  box-shadow: 0 0 0 3px var(--oc-accent-soft);
}

.oc-page-actions {
  display: flex;
  gap: 12px;
  justify-content: center;
}

.oc-page-dim {
  margin: 0;
  color: var(--oc-text-dim);
  font-size: 13px;
  text-align: center;
}

.oc-page-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.oc-page-table th {
  padding: 6px 10px;
  background-color: var(--oc-surface-2);
  color: var(--oc-text-dim);
  font-weight: normal;
  text-align: left;
}

.oc-page-table td {
  padding: 6px 10px;
  border-top: 1px solid var(--oc-hairline);
}
</style>
