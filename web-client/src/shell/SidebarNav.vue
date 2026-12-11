<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from "vue";
import { RouterLink, useRoute } from "vue-router";
import { useI18n } from "vue-i18n";
import { plugins } from "../registry/plugins";
import type { ClientPlugin, PluginNavItem } from "../registry/types";

const { t } = useI18n();
const route = useRoute();

/* 展开的子面板所属插件 id；null = 收起 */
const openId = ref<string | null>(null);
const rootEl = ref<HTMLElement | null>(null);

/** 有 nav 条目的插件才上轨道；按 sideSlot 分上/下两个插入方向 */
const topPlugins = computed(() =>
  plugins.filter(
    (plugin) => (plugin.nav?.length ?? 0) > 0 && (plugin.sideSlot ?? "top") === "top",
  ),
);
const bottomPlugins = computed(() =>
  plugins.filter(
    (plugin) => (plugin.nav?.length ?? 0) > 0 && plugin.sideSlot === "bottom",
  ),
);
const openPlugin = computed(
  () => plugins.find((plugin) => plugin.id === openId.value) ?? null,
);

/** 轨道图标：插件级 icon 优先，缺省回退首个带 icon 的 nav 条目 */
function railIcon(plugin: ClientPlugin): string {
  return plugin.icon ?? plugin.nav?.find((item) => item.icon !== undefined)?.icon ?? "";
}

/** 轨道徽标：该插件可见条目徽标之和 */
function railBadge(plugin: ClientPlugin): number {
  return (plugin.nav ?? []).reduce(
    (sum, item) =>
      sum + (item.visible() ? Math.max(0, Math.trunc(item.badge?.() ?? 0)) : 0),
    0,
  );
}

function toggle(id: string): void {
  openId.value = openId.value === id ? null : id;
}

/* 点别处收起：子面板绝对定位在 aside 内部，rail 与面板内的点击不触发收起 */
function onDocumentClick(event: MouseEvent): void {
  if (
    openId.value !== null &&
    rootEl.value !== null &&
    !rootEl.value.contains(event.target as Node)
  ) {
    openId.value = null;
  }
}

/* 跳转子页面后收起子面板 */
watch(
  () => route.fullPath,
  () => {
    openId.value = null;
  },
);

onMounted(() => {
  document.addEventListener("click", onDocumentClick);
});
onBeforeUnmount(() => {
  document.removeEventListener("click", onDocumentClick);
});

const navItemsOf = (plugin: ClientPlugin): PluginNavItem[] => plugin.nav ?? [];
</script>

<template>
  <aside ref="rootEl" class="sidebar">
    <nav class="rail">
      <!-- 上插入区：插件图标（点击弹出右侧子面板，再点同一图标收起） -->
      <div class="rail-section">
        <button
          v-for="plugin in topPlugins"
          :key="plugin.id"
          type="button"
          class="rail-item"
          :class="{ 'rail-item-active': openId === plugin.id }"
          :title="plugin.name"
          @click="toggle(plugin.id)"
        >
          <i v-if="railIcon(plugin) !== ''" :class="railIcon(plugin)"></i>
          <span v-else class="rail-fallback">{{ plugin.name.slice(0, 1) }}</span>
          <span v-if="railBadge(plugin) > 0" class="rail-badge">{{ railBadge(plugin) }}</span>
        </button>
      </div>
      <!-- 下插入区：底部默认设置入口 -->
      <div class="rail-section rail-section-bottom">
        <button
          v-for="plugin in bottomPlugins"
          :key="plugin.id"
          type="button"
          class="rail-item"
          :class="{ 'rail-item-active': openId === plugin.id }"
          :title="plugin.name"
          @click="toggle(plugin.id)"
        >
          <i v-if="railIcon(plugin) !== ''" :class="railIcon(plugin)"></i>
          <span v-else class="rail-fallback">{{ plugin.name.slice(0, 1) }}</span>
          <span v-if="railBadge(plugin) > 0" class="rail-badge">{{ railBadge(plugin) }}</span>
        </button>
        <RouterLink
          to="/settings"
          class="rail-item"
          active-class="rail-item-active"
          :title="t('shell.nav.settings')"
        >
          <i class="fa-solid fa-gear"></i>
        </RouterLink>
      </div>
    </nav>

    <!-- side navigator child：选中插件的子页面按钮与分组 -->
    <Transition name="panel">
      <div v-if="openPlugin !== null" class="child-panel">
        <p class="panel-caption">{{ openPlugin.name }}</p>
        <nav class="panel-nav">
          <template v-for="item in navItemsOf(openPlugin)" :key="item.path">
            <RouterLink
              v-if="item.visible()"
              :to="item.path"
              class="panel-item"
              active-class="panel-item-active"
            >
              <i v-if="item.icon !== undefined" :class="item.icon" class="panel-item-icon"></i>
              <span class="panel-item-label">{{ t(item.labelKey) }}</span>
              <span
                v-if="(item.badge?.() ?? 0) > 0"
                class="panel-badge"
              >{{ item.badge?.() ?? 0 }}</span>
            </RouterLink>
          </template>
          <template v-for="group in openPlugin.navGroups ?? []" :key="group.labelKey">
            <p class="panel-caption panel-caption-group">{{ t(group.labelKey) }}</p>
            <template v-for="item in group.items" :key="item.path">
              <RouterLink
                v-if="item.visible()"
                :to="item.path"
                class="panel-item"
                active-class="panel-item-active"
              >
                <i v-if="item.icon !== undefined" :class="item.icon" class="panel-item-icon"></i>
                <span class="panel-item-label">{{ t(item.labelKey) }}</span>
                <span
                  v-if="(item.badge?.() ?? 0) > 0"
                  class="panel-badge"
                >{{ item.badge?.() ?? 0 }}</span>
              </RouterLink>
            </template>
          </template>
        </nav>
      </div>
    </Transition>
  </aside>
</template>

<style scoped>
.sidebar {
  position: relative;
  height: 100%;
  min-width: 0;
  display: flex;
  background-color: var(--oc-surface);
  border-right: 1px solid var(--oc-border);
}

/* 图标轨道 */
.rail {
  width: 56px;
  height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.rail-section {
  display: flex;
  flex-direction: column;
  align-items: stretch;
  padding: var(--oc-space-sm) 0 0;
}

.rail-section-bottom {
  padding: 0 0 var(--oc-space-sm);
}

.rail-item {
  position: relative;
  height: 44px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: none;
  background: transparent;
  color: var(--oc-text);
  font-size: 20px;
  cursor: pointer;
  text-decoration: none;
}

.rail-item:hover {
  color: var(--oc-accent);
  background-color: var(--oc-accent-soft);
}

.rail-item-active {
  color: var(--oc-accent);
  background-color: var(--oc-accent-soft);
  box-shadow: inset 2px 0 0 var(--oc-accent);
}

.rail-fallback {
  font-size: 14px;
  font-weight: 700;
}

.rail-badge {
  position: absolute;
  top: 4px;
  right: 4px;
  min-width: 16px;
  padding: 0 4px;
  border-radius: 8px;
  background-color: var(--oc-accent);
  color: var(--oc-text-on-accent);
  font-size: 10px;
  line-height: 16px;
}

/* 子面板：轨道右侧弹出 */
.child-panel {
  position: absolute;
  left: 100%;
  top: 0;
  bottom: 0;
  width: 200px;
  display: flex;
  flex-direction: column;
  padding: var(--oc-space-sm) 0;
  background-color: var(--oc-surface);
  border-right: 1px solid var(--oc-border);
  border-top: 1px solid var(--oc-border);
  box-shadow: var(--oc-shadow-1);
  overflow: auto;
  z-index: 30;
}

.panel-nav {
  display: flex;
  flex-direction: column;
}

.panel-caption {
  margin: var(--oc-space-sm) var(--oc-space-sm) 8px;
  font-size: 13px;
  color: var(--oc-text);
  opacity: 0.55;
}

.panel-caption:first-child {
  margin-top: 0;
}

.panel-caption-group:not(:first-child) {
  margin-top: var(--oc-space-sm);
}

.panel-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px var(--oc-space-sm);
  color: var(--oc-text);
  text-decoration: none;
  white-space: nowrap;
  overflow: hidden;
  cursor: pointer;
}

.panel-item-icon {
  width: 18px;
  text-align: center;
  font-size: 15px;
  color: var(--oc-text-dim);
  flex-shrink: 0;
}

.panel-item-label {
  overflow: hidden;
  text-overflow: ellipsis;
}

.panel-item:hover {
  filter: brightness(75%);
}

.panel-item:hover .panel-item-icon,
.panel-item-active .panel-item-icon {
  color: var(--oc-accent);
}

.panel-item-active {
  color: var(--oc-accent);
  background-color: var(--oc-accent-soft);
  box-shadow: inset 2px 0 0 var(--oc-accent);
}

.panel-badge {
  margin-left: auto;
  min-width: 18px;
  padding: 0 5px;
  border-radius: 9px;
  background-color: var(--oc-accent);
  color: var(--oc-text-on-accent);
  font-size: 11px;
  line-height: 18px;
  text-align: center;
  flex-shrink: 0;
}

.panel-enter-active,
.panel-leave-active {
  transition: opacity 0.15s ease, transform 0.15s ease;
}

.panel-enter-from,
.panel-leave-to {
  opacity: 0;
  transform: translateX(-8px);
}
</style>
