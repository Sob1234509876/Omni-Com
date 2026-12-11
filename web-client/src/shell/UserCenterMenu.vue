<script setup lang="ts">
import { computed, onMounted, ref, watch } from "vue";
import { useRouter } from "vue-router";
import { useI18n } from "vue-i18n";
import type { UserCenterApi } from "../registry/types";

const props = defineProps<{
  userCenter: UserCenterApi;
}>();

const { t } = useI18n();
const router = useRouter();

const menuOpen = ref(false);
const avatarFailed = ref(false);

/* avatarUrl 闭包读 store，在渲染期调用即保持响应性 */
const avatarUrl = computed(() => props.userCenter.avatarUrl());
const isLoggedIn = computed(() => props.userCenter.isLoggedIn());

watch(avatarUrl, () => {
  avatarFailed.value = false;
});

/* 刷新页面后会话仍在但资料未加载：拉一次资料以恢复头像；失败静默走占位图标 */
onMounted(async () => {
  const uc = props.userCenter;
  if (uc.isLoggedIn() && uc.avatarUrl() === null && uc.refresh !== undefined) {
    try {
      await uc.refresh();
    } catch {
      /* 网络错误静默：占位图标兜底 */
    }
  }
});

function go(path: string): void {
  menuOpen.value = false;
  void router.push(path);
}

/* 可选入口（security/details）只有插件声明了路径才出现，脚本里做空值收敛 */
function goSecurity(): void {
  const path = props.userCenter.pages.security;
  if (path !== undefined) go(path);
}

function goDetails(): void {
  const path = props.userCenter.pages.details;
  if (path !== undefined) go(path);
}
</script>

<template>
  <!--
    用户中心元素：圆形（头像裁圆显示 / 无头像用 fa-user 裁圆占位）。
    登录态：右键 → 个人中心；悬停 → 个人中心 / 退出登录 / 注销用户。
    未登录：点击或右键 → 登录页。
  -->
  <div
    v-if="isLoggedIn"
    class="uc-wrapper"
    @mouseenter="menuOpen = true"
    @mouseleave="menuOpen = false"
  >
    <button
      type="button"
      class="uc-circle"
      :title="t('osa.nav.me')"
      @click="go(props.userCenter.pages.me)"
      @contextmenu.prevent="go(props.userCenter.pages.me)"
    >
      <img
        v-if="avatarUrl !== null && !avatarFailed"
        class="uc-avatar"
        :src="avatarUrl"
        alt="avatar"
        @error="avatarFailed = true"
      />
      <i v-else class="fa-solid fa-user uc-avatar-fallback"></i>
    </button>
    <Transition name="uc-menu">
      <ul v-if="menuOpen" class="uc-menu">
        <li>
          <button type="button" class="uc-menu-item" @click="go(props.userCenter.pages.me)">
            <i class="fa-solid fa-user uc-menu-icon"></i>
            <span>{{ t("osa.nav.me") }}</span>
          </button>
        </li>
        <li v-if="props.userCenter.pages.security !== undefined">
          <button type="button" class="uc-menu-item" @click="goSecurity">
            <i class="fa-solid fa-shield-halved uc-menu-icon"></i>
            <span>{{ t("osa.nav.security") }}</span>
          </button>
        </li>
        <li v-if="props.userCenter.pages.details !== undefined">
          <button type="button" class="uc-menu-item" @click="goDetails">
            <i class="fa-solid fa-id-card uc-menu-icon"></i>
            <span>{{ t("osa.nav.details") }}</span>
          </button>
        </li>
        <li>
          <button type="button" class="uc-menu-item" @click="go(props.userCenter.pages.logout)">
            <i class="fa-solid fa-arrow-right-from-bracket uc-menu-icon"></i>
            <span>{{ t("osa.nav.logout") }}</span>
          </button>
        </li>
        <li>
          <button
            type="button"
            class="uc-menu-item uc-menu-item-danger"
            @click="go(props.userCenter.pages.deleteAccount)"
          >
            <i class="fa-solid fa-user-minus uc-menu-icon"></i>
            <span>{{ t("osa.nav.delete") }}</span>
          </button>
        </li>
      </ul>
    </Transition>
  </div>

  <button
    v-else
    type="button"
    class="uc-circle uc-circle-empty"
    :title="t('osa.nav.login')"
    @click="go(props.userCenter.pages.login)"
    @contextmenu.prevent="go(props.userCenter.pages.login)"
  >
    <i class="fa-solid fa-user uc-avatar-fallback"></i>
  </button>
</template>

<style scoped>
.uc-wrapper {
  position: relative;
  display: flex;
  align-items: center;
}

.uc-circle {
  width: 36px;
  height: 36px;
  padding: 0;
  border: 1px solid var(--oc-border);
  border-radius: 50%;
  overflow: hidden;
  background-color: var(--oc-surface-2);
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
}

.uc-circle:hover {
  border-color: var(--oc-accent);
  box-shadow: 0 0 0 3px var(--oc-accent-soft);
}

.uc-circle-empty {
  color: var(--oc-text-dim);
}

.uc-avatar {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  object-fit: cover;
}

.uc-avatar-fallback {
  /* 无头像占位：fa-user 裁剪进圆（居中 + 覆盖裁切），不需要 fa-circle-user */
  font-size: 20px;
  line-height: 1;
  transform: scale(1.35);
}

.uc-menu {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  min-width: 160px;
  margin: 0;
  padding: 4px;
  list-style: none;
  background-color: var(--oc-surface-2);
  border: 1px solid var(--oc-border);
  border-radius: 8px;
  box-shadow: var(--oc-shadow-2);
  z-index: 50;
}

.uc-menu-item {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--oc-text);
  font-family: inherit;
  font-size: 14px;
  text-align: left;
  white-space: nowrap;
  cursor: pointer;
}

.uc-menu-item:hover {
  background-color: var(--oc-accent-soft);
  color: var(--oc-accent);
}

.uc-menu-item-danger:hover {
  background-color: rgb(255 96 96 / 14%);
  color: rgb(255 128 128);
}

.uc-menu-icon {
  width: 16px;
  text-align: center;
  color: inherit;
}

.uc-menu-enter-active,
.uc-menu-leave-active {
  transition: opacity 0.12s ease, transform 0.12s ease;
}

.uc-menu-enter-from,
.uc-menu-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}
</style>
