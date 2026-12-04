<script setup lang="ts">
import { useI18n } from "vue-i18n";
import type { OcLiveObject, OcOrderUpdateFrame } from "../api/types";

/** 实体列表：WS entity-update 累积出的本地实时对象表，点行选中；当前订单进度列取 order-update 帧 */
const props = defineProps<{
  entities: OcLiveObject[];
  /** 实体 id → 最新 order-update 帧（hostKind=entity）；无帧则进度列显示 — */
  orders: Map<number, OcOrderUpdateFrame>;
  selectedId: number | null;
}>();

const emit = defineEmits<{
  select: [id: number | null];
}>();

const { t } = useI18n();

function toggle(id: number): void {
  emit("select", props.selectedId === id ? null : id);
}

/** 进度列文案：无帧显示 —，有帧显示「订单类型 · 状态 · 百分比」 */
function orderCell(id: number): string {
  const frame = props.orders.get(id);
  if (frame === undefined) return "—";
  const type = frame.current === null ? "—" : frame.current.type;
  const percent = (frame.fraction * 100).toFixed(0);
  return `${type} · ${frame.state} · ${percent}%`;
}
</script>

<template>
  <div class="entity-table">
    <p v-if="entities.length === 0" class="entity-table-empty">
      {{ t("oc.entity.empty") }}
    </p>
    <template v-else>
      <p class="entity-table-count">
        {{ t("oc.entity.count", { n: entities.length }) }}
      </p>
      <div class="entity-table-scroll">
        <table>
          <thead>
            <tr>
              <th>{{ t("oc.entity.id") }}</th>
              <th>{{ t("oc.entity.typeName") }}</th>
              <th>{{ t("oc.entity.x") }}</th>
              <th>{{ t("oc.entity.y") }}</th>
              <th>{{ t("oc.entity.health") }}</th>
              <th>{{ t("oc.entity.shield") }}</th>
              <th>{{ t("oc.entity.order") }}</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="entity in entities"
              :key="entity.id"
              :class="{ 'entity-table-selected': entity.id === selectedId }"
              @click="toggle(entity.id)"
            >
              <td>{{ entity.id }}</td>
              <td>{{ entity.typeName }}</td>
              <td>{{ entity.x.toFixed(2) }}</td>
              <td>{{ entity.y.toFixed(2) }}</td>
              <td>{{ entity.health }}</td>
              <td>{{ entity.shield }}</td>
              <td>{{ orderCell(entity.id) }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </template>
  </div>
</template>

<style scoped>
.entity-table-count {
  margin: 0 0 8px;
  color: var(--oc-text-dim);
  font-size: 13px;
  text-align: center;
}

.entity-table-scroll {
  max-height: 240px;
  overflow-y: auto;
  border: 1px solid var(--oc-border);
  border-radius: 8px;
}

.entity-table table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.entity-table th {
  position: sticky;
  top: 0;
  padding: 6px 10px;
  background-color: var(--oc-surface-2);
  color: var(--oc-text-dim);
  font-weight: normal;
  text-align: left;
}

.entity-table td {
  padding: 6px 10px;
  border-top: 1px solid var(--oc-hairline);
}

.entity-table tbody tr {
  cursor: pointer;
}

.entity-table tbody tr:hover {
  background-color: var(--oc-surface-3);
}

.entity-table-selected,
.entity-table-selected:hover {
  background-color: var(--oc-accent-soft);
}

.entity-table-empty {
  margin: 0;
  color: var(--oc-text-dim);
  font-size: 13px;
  text-align: center;
}
</style>
