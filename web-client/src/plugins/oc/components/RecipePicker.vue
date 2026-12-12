<script setup lang="ts">
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import { displayNameOf, recipes } from "../game/registry";

/**
 * 可搜索配方下拉：来自 registry recipe 列表（category 提示过滤，缺席全显）。
 * 点选即选定（chosen），父组件再按语义发 PRODUCE / TRAIN / BUILD。
 */
const props = defineProps<{
  /** 配方类别提示（produce/train/build）；undefined = 不过滤 */
  category?: string;
  kind: "item" | "entity" | "building";
}>();

const emit = defineEmits<{ pick: [recipeName: string] }>();

const { t } = useI18n();
const search = ref("");
const chosen = ref<string | null>(null);

const filtered = computed(() => {
  const query = search.value.trim().toLowerCase();
  const all = recipes(props.category);
  if (query === "") return all.slice(0, 8);
  return all
    .filter(
      (entry) =>
        entry.name.toLowerCase().includes(query) ||
        displayNameOf(entry).toLowerCase().includes(query) ||
        entry.description.toLowerCase().includes(query),
    )
    .slice(0, 8);
});

function choose(name: string): void {
  chosen.value = name;
  search.value = "";
  emit("pick", name);
}

/** 配方键 → 显示名（服务端 displayName 优先，缺席回退键本身） */
function labelOf(name: string): string {
  const entry = recipes(undefined).find((candidate) => candidate.name === name);
  return entry === undefined ? name : displayNameOf(entry);
}
</script>

<template>
  <div class="recipe-picker">
    <input
      v-model="search"
      class="recipe-search"
      :placeholder="t('oc.game.panel.recipePlaceholder')"
    />
    <p v-if="chosen !== null" class="recipe-chosen">
      {{ t("oc.game.panel.recipeChosen") }}: {{ labelOf(chosen) }}
    </p>
    <div v-if="search.trim() !== ''" class="recipe-list">
      <button
        v-for="entry in filtered"
        :key="entry.name"
        type="button"
        class="recipe-option"
        @click="choose(entry.name)"
      >
        {{ displayNameOf(entry) }}
      </button>
      <p v-if="filtered.length === 0" class="recipe-empty">
        {{ t("oc.game.tools.noResults") }}
      </p>
    </div>
  </div>
</template>

<style scoped>
.recipe-picker {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.recipe-search {
  width: 100%;
  height: 28px;
  font-size: 12px;
}

.recipe-chosen {
  margin: 0;
  font-size: 12px;
  color: var(--oc-accent);
  word-break: break-all;
}

.recipe-list {
  display: flex;
  flex-direction: column;
  border: 1px solid var(--oc-border);
  border-radius: 6px;
  overflow: hidden;
}

.recipe-option {
  padding: 6px 8px;
  border: none;
  background: transparent;
  color: var(--oc-text);
  font-family: inherit;
  font-size: 12px;
  text-align: left;
  cursor: pointer;
}

.recipe-option:hover {
  background-color: var(--oc-accent-soft);
  color: var(--oc-accent);
}

.recipe-empty {
  margin: 0;
  padding: 6px 8px;
  color: var(--oc-text-dim);
  font-size: 12px;
}
</style>
