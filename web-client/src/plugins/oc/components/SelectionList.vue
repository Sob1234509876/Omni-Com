<script setup lang="ts">
import { computed } from "vue";
import { useI18n } from "vue-i18n";
import { buildings, clearSelection, entities, portals, selectOnly, selectedIds, uiVersion } from "../game/state";
import { COMBAT_TYPES, ENGINEER_TYPES } from "../game/constants";
import { displayNameOfType } from "../game/registry";

/**
 * 右侧选择列表：按类型分组（图标 + 类型名 + 数量），优先级 = 可攻击实体 →
 * 工程师类 → 建筑 → 传送门 → 其他；大范围框选同样按此整理。点分组重新选中该组，
 * 点列表外空白（画布空地）清空选择。
 */
const { t } = useI18n();

type GroupKind = "combat" | "engineer" | "building" | "portal" | "other";

interface SelectionGroup {
  kind: GroupKind;
  typeName: string;
  ids: number[];
}

const KIND_ORDER: GroupKind[] = ["combat", "engineer", "building", "portal", "other"];

const groupIcon: Record<GroupKind, string> = {
  combat: "fa-solid fa-shield-halved",
  engineer: "fa-solid fa-helmet-safety",
  building: "fa-solid fa-warehouse",
  other: "fa-solid fa-circle-dot",
  portal: "fa-solid fa-door-open",
};

const groups = computed<SelectionGroup[]>(() => {
  void uiVersion.value;
  const map = new Map<string, SelectionGroup>();
  for (const id of selectedIds.value) {
    const entity = entities.get(id);
    if (entity !== undefined) {
      const kind: GroupKind = COMBAT_TYPES.has(entity.typeName)
        ? "combat"
        : ENGINEER_TYPES.has(entity.typeName)
          ? "engineer"
          : "other";
      upsert(map, entity.typeName, kind, id);
      continue;
    }
    const building = buildings.get(id);
    if (building !== undefined) {
      upsert(map, building.typeName, "building", id);
      continue;
    }
    // 已放置的传送门（第三类选中对象）归「传送门」组
    const portal = portals.get(id);
    if (portal !== undefined) {
      upsert(map, portal.typeName, "portal", id);
    }
  }
  return Array.from(map.values()).sort(
    (a, b) => KIND_ORDER.indexOf(a.kind) - KIND_ORDER.indexOf(b.kind),
  );
});

function upsert(
  map: Map<string, SelectionGroup>,
  typeName: string,
  kind: GroupKind,
  id: number,
): void {
  const existing = map.get(typeName);
  if (existing === undefined) {
    map.set(typeName, { typeName, kind, ids: [id] });
  } else {
    existing.ids.push(id);
  }
}
</script>

<template>
  <div v-if="groups.length > 0" class="selection-list">
    <p class="list-caption">{{ t("oc.game.list.title") }}</p>
    <button
      v-for="group in groups"
      :key="group.typeName"
      type="button"
      class="list-group"
      :class="`list-group-${group.kind}`"
      @click="selectOnly(group.ids)"
    >
      <i :class="groupIcon[group.kind]" class="list-icon"></i>
      <span class="list-name">{{ displayNameOfType(group.typeName) }}</span>
      <span class="list-count">{{ group.ids.length }}</span>
    </button>
    <button type="button" class="list-clear" @click="clearSelection">
      <i class="fa-solid fa-xmark"></i>
      {{ t("oc.game.list.clear") }}
    </button>
  </div>
</template>

<style scoped>
/* bottom 抬高让开右下角（WS 状态角标），列表变短由内部滚动兜底 */
.selection-list {
  position: absolute;
  top: 186px;
  right: 8px;
  bottom: 60px;
  width: 170px;
  z-index: 15;
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 8px;
  border: 1px solid var(--oc-border);
  border-radius: 10px;
  background-color: rgb(16 16 16 / 78%);
  overflow-y: auto;
}

.list-caption {
  margin: 0 0 4px;
  font-size: 11px;
  color: var(--oc-text-dim);
  text-transform: uppercase;
  letter-spacing: 0.5px;
}

.list-group {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 8px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--oc-text);
  font-family: inherit;
  font-size: 12px;
  text-align: left;
  cursor: pointer;
}

.list-group:hover {
  background-color: var(--oc-accent-soft);
}

.list-icon {
  width: 16px;
  font-size: 12px;
  color: var(--oc-text-dim);
}

.list-group-combat .list-icon {
  color: #8ab4ff;
}

.list-group-engineer .list-icon {
  color: var(--oc-accent);
}

.list-group-building .list-icon {
  color: #c8be96;
}

.list-group-other .list-icon {
  color: var(--oc-text-dim);
}

.list-name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.list-count {
  color: var(--oc-warn-text);
}

.list-clear {
  margin-top: 6px;
  padding: 5px;
  border: 1px solid var(--oc-border);
  border-radius: 6px;
  background: transparent;
  color: var(--oc-text-dim);
  font-family: inherit;
  font-size: 11px;
  cursor: pointer;
}

.list-clear:hover {
  color: var(--oc-text);
  border-color: var(--oc-text-dim);
}
</style>
