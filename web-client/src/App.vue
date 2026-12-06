<script setup lang="ts">
import { RouterView } from "vue-router";
import TopNav from "./shell/TopNav.vue";
import SidebarNav from "./shell/SidebarNav.vue";
import ToastHost from "./shared/toast/ToastHost.vue";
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
