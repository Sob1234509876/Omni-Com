<script setup lang="ts">
import { useI18n } from "vue-i18n";

const { t } = useI18n();
</script>

<template>
  <!-- 壳层占位页：设置内容与样式后续研究 -->
  <section class="settings-page">
    <h1 class="settings-title">
      <i class="fa-solid fa-gear settings-title-icon"></i>
      <span>{{ t("shell.nav.settings") }}</span>
    </h1>
    <p class="settings-hint">{{ t("shell.settings.placeholder") }}</p>
  </section>
</template>

<style scoped>
.settings-page {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--oc-space-sm);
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

.settings-hint {
  margin: 0;
  color: var(--oc-text-dim);
}
</style>
