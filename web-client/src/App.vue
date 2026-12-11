<script setup lang="ts">
import { watch } from "vue";
import { RouterView } from "vue-router";
import TopNav from "./shell/TopNav.vue";
import SidebarNav from "./shell/SidebarNav.vue";
import ToastHost from "./shared/toast/ToastHost.vue";
import { useSettingsStore } from "./shell/settingsStore";

/* 主题跟随设置 store：设置页保存后即时生效（首帧前的一次已由 main.ts 写好） */
const settings = useSettingsStore();
watch(
  () => settings.theme,
  (theme) => {
    document.documentElement.dataset.theme = theme;
  },
);
</script>

<template>
  <div class="app-shell">
    <TopNav />
    <div class="app-body">
      <SidebarNav />
      <main class="page-area">
        <RouterView v-slot="{ Component }">
          <KeepAlive>
            <component :is="Component" />
          </KeepAlive>
        </RouterView>
      </main>
    </div>
  </div>
  <ToastHost />
</template>
