<script setup lang="ts">
import { reactive } from "vue";
import { useI18n } from "vue-i18n";
import UiButton from "../shared/components/UiButton.vue";
import UiCard from "../shared/components/UiCard.vue";
import UiInput from "../shared/components/UiInput.vue";
import { plugins } from "../registry/plugins";
import type { ClientPlugin, PluginSettingDef } from "../registry/types";
import { showToast } from "../shared/toast/toast";

const { t } = useI18n();

/** 只渲染声明了设置的插件（每插件一节，节标题 = 插件名）；OC 未声明则不出现 */
const sections = plugins.filter(
  (plugin): plugin is ClientPlugin & { settings: PluginSettingDef[] } =>
    plugin.settings !== undefined && plugin.settings.length > 0,
);

/** 本地草稿：key = localStorage 存储键，value = 输入框当前值；预填 localStorage 现值 */
const draft = reactive<Record<string, string>>({});
for (const plugin of sections) {
  for (const setting of plugin.settings) {
    draft[setting.key] = localStorage.getItem(setting.key) ?? "";
  }
}

/* noUncheckedIndexedAccess 下 Record 索引访问是 string | undefined，
   经由读写两个小函数收窄，供 UiInput 的 v-model 拆绑使用 */
function settingValue(key: string): string {
  return draft[key] ?? "";
}

function updateSettingValue(key: string, value: string): void {
  draft[key] = value;
}

/**
 * 全量写回 localStorage。空值走 removeItem，与插件 store 的 setBaseUrl 约定一致
 * （空 = 同源/代理，不落盘）。
 *
 * 生效时机：OSA/OSC 的 baseUrl 访问器（configureBaseUrlAccessor）虽是每次请求惰性
 * 调用，但读的是插件 store 的 state——state 在 store 创建时从 localStorage 快照
 * （见各插件 stores/session.ts），本页只写 localStorage 不动 store，因此保存后需
 * 刷新页面才生效，toast detail 里提示。
 */
function save(): void {
  for (const [key, value] of Object.entries(draft)) {
    if (value === "") {
      localStorage.removeItem(key);
    } else {
      localStorage.setItem(key, value);
    }
  }
  showToast(t("shell.settings.saved"), t("shell.settings.refreshHint"));
}
</script>

<template>
  <section class="settings-page">
    <h1 class="settings-title">
      <i class="fa-solid fa-gear settings-title-icon"></i>
      <span>{{ t("shell.nav.settings") }}</span>
    </h1>
    <UiCard v-for="plugin in sections" :key="plugin.id" :title="plugin.name">
      <div class="settings-section">
        <UiInput
          v-for="setting in plugin.settings"
          :key="setting.key"
          :model-value="settingValue(setting.key)"
          :label="t(setting.labelKey)"
          :placeholder="setting.placeholder ?? ''"
          @update:model-value="updateSettingValue(setting.key, $event)"
        />
      </div>
    </UiCard>
    <UiButton variant="primary" @click="save">
      {{ t("shell.settings.save") }}
    </UiButton>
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

.settings-title {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0;
  font-size: 24px;
}

.settings-title-icon {
  color: var(--oc-accent);
}

.settings-section {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--oc-space-sm);
  margin-bottom: var(--oc-space-sm);
}
</style>
