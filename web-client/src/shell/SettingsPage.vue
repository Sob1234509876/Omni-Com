<script setup lang="ts">
import { computed, reactive } from "vue";
import { useI18n } from "vue-i18n";
import UiButton from "../shared/components/UiButton.vue";
import UiCard from "../shared/components/UiCard.vue";
import UiInput from "../shared/components/UiInput.vue";
import {
  allSettingsSections,
  SHELL_SETTINGS_ID,
} from "../registry/settings";
import type { SettingsSection } from "../registry/settings";
import type { PluginSettingDef } from "../registry/types";
import { useSettingsStore } from "./settingsStore";
import { showToast } from "../shared/toast/toast";

const { t } = useI18n();
const store = useSettingsStore();

/** 全量设置节：壳层节在最前，之后按 plugins 注册顺序跟各插件节 */
const sections: SettingsSection[] = allSettingsSections();

/** 节标题：壳层节 owner 是 i18n 键需翻译；插件节 owner 是插件名（字面展示名）直接输出 */
function sectionTitle(section: SettingsSection): string {
  return section.ownerKey === SHELL_SETTINGS_ID ? t(section.owner) : section.owner;
}

/** 控件类型：老声明（如 OSA 的 baseUrl）没有 type 字段，缺省按 string 处理 */
function settingType(def: PluginSettingDef): "string" | "boolean" | "enum" {
  return def.type ?? "string";
}

/** 本地草稿：key = localStorage 存储键，value = 当前编辑值；预填 store 已保存值（含 default 回退） */
const draft = reactive<Record<string, string>>({});
for (const section of sections) {
  for (const def of section.defs) {
    draft[def.key] = store.get(def.key);
  }
}

/* noUncheckedIndexedAccess 下 Record 索引访问是 string | undefined，
   经由读写两个小函数收窄，供各控件的绑定使用 */
function draftValue(key: string): string {
  return draft[key] ?? "";
}

function updateDraft(key: string, value: string): void {
  draft[key] = value;
}

function onCheckboxChange(key: string, event: Event): void {
  const target = event.target as HTMLInputElement;
  updateDraft(key, target.checked ? "true" : "false");
}

function onSelectChange(key: string, event: Event): void {
  const target = event.target as HTMLSelectElement;
  updateDraft(key, target.value);
}

/** dirty：任一项草稿 ≠ store 已保存值（含 default 回退）时为真，才启用保存/恢复按钮 */
const dirty = computed(() =>
  sections.some((section) =>
    section.defs.some((def) => draftValue(def.key) !== store.get(def.key)),
  ),
);

/** 恢复当前设置：草稿整体回滚为已保存值（dirty 随之归零） */
function restore(): void {
  for (const section of sections) {
    for (const def of section.defs) {
      draft[def.key] = store.get(def.key);
    }
  }
}

/**
 * 保存设置：草稿全量写回 localStorage 并刷新 store 快照。
 * 生效时机：主题经 store → App.vue 的 watch 即时生效；OSA/OSC/OC 的 baseUrl 是
 * 插件 store 创建时从 localStorage 快照的（见各插件 stores/session.ts），需刷新
 * 页面才生效，toast detail 里提示。
 */
function save(): void {
  store.setRaw({ ...draft });
  showToast(t("shell.settings.saved"), t("shell.settings.refreshHint"));
}
</script>

<template>
  <section class="settings-page">
    <!-- 顶行：标题居左，dirty 提示 + 恢复/保存按钮居右（均 dirty 才可点） -->
    <div class="settings-header">
      <h1 class="settings-title">
        <i class="fa-solid fa-gear settings-title-icon"></i>
        <span>{{ t("shell.nav.settings") }}</span>
      </h1>
      <div class="settings-actions">
        <span v-if="dirty" class="settings-dirty-hint">
          {{ t("shell.settings.dirtyHint") }}
        </span>
        <UiButton :disabled="!dirty" @click="restore">
          {{ t("shell.settings.restore") }}
        </UiButton>
        <UiButton variant="primary" :disabled="!dirty" @click="save">
          {{ t("shell.settings.save") }}
        </UiButton>
      </div>
    </div>

    <UiCard v-for="section in sections" :key="section.ownerKey" :title="sectionTitle(section)">
      <div class="settings-section">
        <!-- 每个设置一行：左设置名、右控件；控件类型按 def.type 分派 -->
        <div v-for="def in section.defs" :key="def.key" class="setting-row">
          <span class="setting-label">{{ t(def.labelKey) }}</span>
          <div class="setting-control">
            <!-- boolean：原生勾选框（UiInput 体系无 checkbox），值按 "true"/"false" 存储 -->
            <input
              v-if="settingType(def) === 'boolean'"
              type="checkbox"
              class="setting-checkbox"
              :checked="draftValue(def.key) === 'true'"
              @change="onCheckboxChange(def.key, $event)"
            />
            <!-- enum：下拉框，选项文案走 i18n -->
            <select
              v-else-if="settingType(def) === 'enum'"
              class="setting-select"
              :value="draftValue(def.key)"
              @change="onSelectChange(def.key, $event)"
            >
              <option
                v-for="choice in def.choices ?? []"
                :key="choice.value"
                :value="choice.value"
              >
                {{ t(choice.labelKey) }}
              </option>
            </select>
            <!-- string：沿用 UiInput；行左标签统一由 .setting-label 提供，
                 其自带 label 藏掉避免重复（display:none 不破坏 label 包裹结构） -->
            <UiInput
              v-else
              :model-value="draftValue(def.key)"
              :label="t(def.labelKey)"
              :placeholder="def.placeholder ?? ''"
              @update:model-value="updateDraft(def.key, $event)"
            />
          </div>
        </div>
      </div>
    </UiCard>
  </section>
</template>

<style scoped>
.settings-page {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--oc-space-sm);
  padding: var(--oc-space-sm) 0;
}

/* 顶行与卡片同宽对齐；放不下时按钮行折到标题下方 */
.settings-header {
  width: 480px;
  max-width: calc(100vw - 64px);
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--oc-space-sm);
}

.settings-title {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0;
  font-size: 24px;
  flex: 1;
  min-width: 0;
}

.settings-title-icon {
  color: var(--oc-accent);
}

.settings-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

/* 顶行按钮比默认（左右 var(--oc-space-md)）收窄一档，避免挤掉标题 */
.settings-actions :deep(.ui-button) {
  padding: 8px var(--oc-space-sm);
}

.settings-dirty-hint {
  color: var(--oc-text-dim);
  font-size: 12px;
  white-space: nowrap;
}

/* 节内容：UiCard 无水平内边距（只有标题有 margin），行内补齐 */
.settings-section {
  display: flex;
  flex-direction: column;
  gap: var(--oc-space-sm);
  padding: 0 var(--oc-space-md) var(--oc-space-sm);
}

.setting-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--oc-space-sm);
  min-height: 32px;
}

.setting-label {
  color: var(--oc-text);
  font-size: 14px;
}

.setting-control {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex: 0 1 auto;
  min-width: 0;
}

/* string 控件：UiInput 撑右半区，自带 label 已被行左标签取代 */
.setting-control :deep(.ui-input) {
  width: 240px;
  max-width: 100%;
  margin: 0;
}

.setting-control :deep(.ui-input-label) {
  display: none;
}

/* boolean 勾选框：global.css 的 input 规则（32px 高 + field 底）需逐项覆写回原生 */
.setting-checkbox {
  width: 18px;
  height: 18px;
  margin: 0;
  padding: 0;
  border: none;
  background: none;
  accent-color: var(--oc-accent);
  cursor: pointer;
}

.setting-checkbox:focus-visible {
  outline: none;
  box-shadow: 0 0 0 3px var(--oc-accent-soft);
}

/* enum 下拉框：global.css 只管 input，这里按 input 同款观感补一套 */
.setting-select {
  height: 32px;
  padding: 0 8px;
  border: 1px solid var(--oc-border);
  border-radius: 4px;
  background-color: var(--oc-field);
  color: var(--oc-text);
  font-family: inherit;
  font-size: 14px;
  cursor: pointer;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.setting-select:focus-visible {
  outline: none;
  border-color: var(--oc-accent);
  box-shadow: 0 0 0 3px var(--oc-accent-soft);
}
</style>
