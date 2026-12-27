<script setup lang="ts">
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import { displayNameOf, recipes, recipesFor } from "../game/registry";
import { showInfo } from "../errors";

/**
 * 可搜索配方下拉：来自 registry recipe 列表（category 过滤，服务端下发类别标记）。
 * 点选即选定并弹出右上角 toast（选中提示不再内嵌面板——面板竖向空间紧张），父组件
 * 再按语义发 PRODUCE / TRAIN / BUILD。
 */
const props = defineProps<{
  /** 配方类别（produce/train/build） */
  category: string;
  kind: "item" | "entity" | "building";
  /** 工厂组件类型注册名：带上就只列该工厂能执行的配方（条目 recipeUsers 过滤） */
  factoryType?: string | null;
}>();

const emit = defineEmits<{ pick: [recipeName: string] }>();

const { t } = useI18n();
const search = ref("");

const filtered = computed(() => {
  const query = search.value.trim().toLowerCase();
  const all = recipesFor(props.category, props.factoryType);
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
  search.value = "";
  showInfo(t("oc.game.panel.recipeChosen") + ": " + labelOf(name));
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
