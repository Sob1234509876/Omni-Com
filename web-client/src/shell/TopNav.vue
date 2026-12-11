<script setup lang="ts">
import { getShellUserCenter, SHELL_ICON, SHELL_TITLE } from "../registry/plugins";
import UserCenterMenu from "./UserCenterMenu.vue";

/* 用户中心可插拔：取注册表中第一个提供 userCenter 的插件（当前即 OSA） */
const userCenter = getShellUserCenter();
</script>

<template>
  <header class="topnav">
    <!-- 左区：Omni Com 品牌区（自旧 SidebarNav 顶部迁来），可被插件覆写 -->
    <div class="topnav-left">
      <slot name="left">
        <img class="brand-icon" :src="SHELL_ICON" alt="Omni Com" />
        <span class="brand-title brand-gradient">{{ SHELL_TITLE }}</span>
      </slot>
    </div>
    <!-- 中区：预留插入区 -->
    <div class="topnav-center">
      <slot name="center" />
    </div>
    <!-- 右区：默认挂用户中心元素 -->
    <div class="topnav-right">
      <slot name="right">
        <UserCenterMenu v-if="userCenter !== null" :user-center="userCenter" />
      </slot>
    </div>
  </header>
</template>

<style scoped>
.topnav {
  height: 48px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: var(--oc-space-sm);
  padding: 0 var(--oc-space-sm);
  background-color: var(--oc-surface);
  border-bottom: 1px solid var(--oc-border);
  z-index: 40;
}

.topnav-left {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.topnav-center {
  flex: 0;
  display: flex;
  align-items: center;
}

.topnav-right {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  min-width: 0;
}

.brand-icon {
  width: 32px;
  height: 32px;
  object-fit: contain;
}

.brand-title {
  font-size: 16px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* 呼应 Omni 图标的蓝紫渐变（色值随主题走 --oc-brand-gradient） */
.brand-gradient {
  background: var(--oc-brand-gradient);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}
</style>
