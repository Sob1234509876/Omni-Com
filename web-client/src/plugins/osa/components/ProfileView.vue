<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import { endpoints } from "../api/endpoints";
import { ApiError } from "../api/client";
import {
  getBio,
  getBackgroundUrl,
  updateAvatar,
  updateProfile,
  uploadBackground,
  uploadBio,
} from "../api/profile";
import { renderMarkdown } from "./markdown";
import { showError, showInfo } from "../errors";
import { useSessionStore } from "../stores/session";

/**
 * 资料页视图：背景图 + 左卡（头像/用户名/简介）+ 右卡（性别/邮箱/生日）。
 * editable = 本人视角：各处出现半透明修改图标；传入的 user 需是 session store
 * 的同一对象（用户名提交成功后直接改写它，同步本地显示与 store）。
 */
const props = defineProps<{
  user: { id: number; username: string; email: string | null; gender?: string | null; birthday?: string | null };
  editable: boolean;
}>();

const { t } = useI18n();
const session = useSessionStore();

/* ---- 头像 ---- */
const avatarBust = ref(0);
const avatarFailed = ref(false);
const avatarBusy = ref(false);

const avatarSrc = computed(() => {
  const base = session.baseUrl || window.location.origin;
  const bust = avatarBust.value === 0 ? "" : `&t=${avatarBust.value}`;
  return `${base}${endpoints.publicAvatar}?id=${props.user.id}${bust}`;
});

watch(avatarSrc, () => {
  avatarFailed.value = false;
});

const avatarInput = ref<HTMLInputElement | null>(null);

function pickAvatar(): void {
  avatarInput.value?.click();
}

async function onAvatarPicked(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0] ?? null;
  input.value = "";
  if (file === null || avatarBusy.value) return;
  avatarBusy.value = true;
  try {
    await updateAvatar(session.jwt, file);
    showInfo(t("osa.profileView.avatarSuccess"));
    avatarBust.value = Date.now();
  } catch (error) {
    showError(error);
  } finally {
    avatarBusy.value = false;
  }
}

/* ---- 用户名（input 切换编辑，Enter/失焦提交，Esc 取消） ---- */
const editingUsername = ref(false);
const usernameDraft = ref("");
const usernameInput = ref<HTMLInputElement | null>(null);
const usernameBusy = ref(false);

async function startUsernameEdit(): Promise<void> {
  usernameDraft.value = props.user.username;
  editingUsername.value = true;
  await nextTick();
  usernameInput.value?.focus();
  usernameInput.value?.select();
}

function cancelUsernameEdit(): void {
  editingUsername.value = false;
}

async function commitUsername(): Promise<void> {
  if (!editingUsername.value) return;
  const next = usernameDraft.value.trim();
  const prev = props.user.username;
  editingUsername.value = false;
  /* 空值或未改动直接退出编辑，不发起请求 */
  if (next === "" || next === prev) return;
  usernameBusy.value = true;
  try {
    await updateProfile(session.jwt, {
      username: next,
      sensitive: false,
    });
    /* 成功才改写：传入对象即 session store 对象，本地显示随之更新；失败时原值原样保留 */
    props.user.username = next;
    showInfo(t("osa.profileView.usernameSuccess"));
  } catch (error) {
    showError(error);
  } finally {
    usernameBusy.value = false;
  }
}

/* ---- 简介（Markdown） ---- */
const bioHtml = ref<string | null>(null);
const bioBusy = ref(false);
const bioInput = ref<HTMLInputElement | null>(null);

async function loadBio(): Promise<void> {
  try {
    bioHtml.value = renderMarkdown(await getBio(props.user.id));
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) {
      bioHtml.value = null;
      return;
    }
    showError(error);
  }
}

function pickBio(): void {
  bioInput.value?.click();
}

async function onBioPicked(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0] ?? null;
  input.value = "";
  if (file === null || bioBusy.value) return;
  bioBusy.value = true;
  try {
    await uploadBio(session.jwt, file);
    showInfo(t("osa.profileView.bioSuccess"));
    await loadBio();
  } catch (error) {
    showError(error);
  } finally {
    bioBusy.value = false;
  }
}

/* ---- 背景图（404 = 无背景，回退页面默认背景） ---- */
const bgBust = ref(Date.now());
const hasBackground = ref(false);
const bgBusy = ref(false);
const backgroundInput = ref<HTMLInputElement | null>(null);

const backgroundUrl = computed(
  () => `${getBackgroundUrl(props.user.id)}?t=${bgBust.value}`,
);

const backgroundStyle = computed(() => {
  if (!hasBackground.value) return undefined;
  return {
    backgroundImage: `linear-gradient(var(--oc-overlay), var(--oc-overlay)), url("${backgroundUrl.value}")`,
  };
});

/** Image 预探测：成功才铺背景，404/失败回退；比较 src 防旧请求晚到覆盖新状态 */
function preloadBackground(): void {
  const probe = new Image();
  probe.onload = () => {
    if (probe.src === backgroundUrl.value) hasBackground.value = true;
  };
  probe.onerror = () => {
    if (probe.src === backgroundUrl.value) hasBackground.value = false;
  };
  probe.src = backgroundUrl.value;
}

watch(backgroundUrl, () => {
  preloadBackground();
});

function pickBackground(): void {
  backgroundInput.value?.click();
}

async function onBackgroundPicked(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0] ?? null;
  input.value = "";
  if (file === null || bgBusy.value) return;
  bgBusy.value = true;
  try {
    await uploadBackground(session.jwt, file);
    showInfo(t("osa.profileView.backgroundSuccess"));
    hasBackground.value = true;
    bgBust.value = Date.now();
  } catch (error) {
    showError(error);
  } finally {
    bgBusy.value = false;
  }
}

/* ---- 右卡 details（只读展示，无修改入口） ---- */
const genderLabel = computed(() => {
  const gender = props.user.gender;
  if (gender !== "male" && gender !== "female" && gender !== "other") {
    return t("osa.profileView.unset");
  }
  return t(`osa.profileView.gender.${gender}`);
});

const emailLabel = computed(() => {
  const email = props.user.email;
  return email !== null && email !== "" ? email : t("osa.profileView.unset");
});

const birthdayLabel = computed(() => {
  const birthday = props.user.birthday;
  return birthday !== undefined && birthday !== null && birthday !== ""
    ? birthday
    : t("osa.profileView.unset");
});

onMounted(() => {
  preloadBackground();
  void loadBio();
});

watch(
  () => props.user.id,
  () => {
    void loadBio();
  },
);
</script>

<template>
  <div
    class="profile-view"
    :class="{ 'profile-view-has-bg': hasBackground }"
    :style="backgroundStyle"
  >
    <div class="pv-cards">
      <!-- 左卡：头像 / 用户名 / ID / 简介 -->
      <section class="pv-card pv-profile">
        <div class="pv-id-row">
          <div class="pv-avatar">
            <img
              v-if="!avatarFailed"
              class="pv-avatar-img"
              :src="avatarSrc"
              alt="avatar"
              @error="avatarFailed = true"
            />
            <i v-else class="fa-solid fa-user pv-avatar-fallback"></i>
            <button
              v-if="editable"
              type="button"
              class="pv-icon-btn pv-icon-cover"
              :title="t('osa.profileView.editAvatar')"
              @click="pickAvatar"
            >
              <i class="fa-solid fa-camera"></i>
            </button>
          </div>
          <div class="pv-name-col">
            <h2 v-if="!editingUsername" class="pv-username">
              <span class="pv-username-text">{{ user.username }}</span>
              <button
                v-if="editable"
                type="button"
                class="pv-icon-btn"
                :title="t('osa.profileView.editUsername')"
                @click="startUsernameEdit"
              >
                <i class="fa-solid fa-pen"></i>
              </button>
            </h2>
            <input
              v-else
              ref="usernameInput"
              v-model="usernameDraft"
              class="pv-username-input"
              type="text"
              @blur="commitUsername"
              @keydown.enter.prevent="commitUsername"
              @keydown.esc.prevent="cancelUsernameEdit"
            />
            <p class="pv-user-id">ID: {{ user.id }}</p>
          </div>
        </div>
        <div class="pv-bio">
          <button
            v-if="editable"
            type="button"
            class="pv-icon-btn pv-bio-edit"
            :title="t('osa.profileView.editBio')"
            @click="pickBio"
          >
            <i class="fa-solid fa-pen"></i>
          </button>
          <!-- bio 渲染自 markdown-it（html:false 全转义），可安全 v-html -->
          <div v-if="bioHtml !== null" class="pv-markdown" v-html="bioHtml"></div>
          <p v-else class="pv-bio-empty">
            {{ t("osa.profileView.bioPlaceholder") }}
          </p>
        </div>
        <button
          v-if="editable"
          type="button"
          class="pv-icon-btn pv-bg-edit"
          :title="t('osa.profileView.editBackground')"
          @click="pickBackground"
        >
          <i class="fa-solid fa-image"></i>
        </button>
      </section>
      <!-- 右卡：details 只读行 -->
      <section class="pv-card pv-details">
        <dl class="pv-detail-list">
          <div class="pv-detail-row">
            <dt class="pv-detail-label">{{ t("osa.profileView.gender") }}</dt>
            <dd class="pv-detail-value">{{ genderLabel }}</dd>
          </div>
          <div class="pv-detail-row">
            <dt class="pv-detail-label">{{ t("osa.profileView.email") }}</dt>
            <dd class="pv-detail-value">{{ emailLabel }}</dd>
          </div>
          <div class="pv-detail-row">
            <dt class="pv-detail-label">{{ t("osa.profileView.birthday") }}</dt>
            <dd class="pv-detail-value">{{ birthdayLabel }}</dd>
          </div>
        </dl>
      </section>
    </div>
    <input
      v-if="editable"
      ref="avatarInput"
      class="pv-file-input"
      type="file"
      accept="image/*"
      @change="onAvatarPicked"
    />
    <input
      v-if="editable"
      ref="bioInput"
      class="pv-file-input"
      type="file"
      accept=".md,.markdown,.text"
      @change="onBioPicked"
    />
    <input
      v-if="editable"
      ref="backgroundInput"
      class="pv-file-input"
      type="file"
      accept="image/*"
      @change="onBackgroundPicked"
    />
  </div>
</template>

<style scoped>
.profile-view {
  width: min(880px, calc(100vw - 64px));
  min-height: 320px;
}

/* 有背景图才包边铺图；无图时完全透明，露出页面默认背景 */
.profile-view-has-bg {
  border: 1px solid var(--oc-border);
  border-radius: var(--oc-radius);
  overflow: hidden;
  background-size: cover;
  background-position: center;
}

.pv-cards {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  gap: var(--oc-space-sm);
  padding: var(--oc-space-md);
}

.pv-card {
  background-color: var(--oc-surface);
  border: 1px solid var(--oc-border);
  border-radius: var(--oc-radius);
  box-shadow: var(--oc-shadow-1);
}

.pv-profile {
  position: relative;
  flex: 1 1 340px;
  min-width: 280px;
  padding: var(--oc-space-md);
}

.pv-details {
  flex: 0 1 280px;
  min-width: 240px;
  padding: var(--oc-space-md) var(--oc-space-sm);
}

.pv-id-row {
  display: flex;
  align-items: center;
  gap: var(--oc-space-sm);
}

/* 头像圆圈：风格对齐 UserCenterMenu 的 uc-circle */
.pv-avatar {
  position: relative;
  width: 96px;
  height: 96px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--oc-border);
  border-radius: 50%;
  overflow: hidden;
  background-color: var(--oc-surface-2);
}

.pv-avatar-img {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  object-fit: cover;
}

.pv-avatar-fallback {
  font-size: 48px;
  line-height: 1;
  transform: scale(1.35);
  color: var(--oc-text-dim);
}

.pv-name-col {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
  flex: 1;
}

.pv-username {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0;
  font-size: 20px;
  overflow-wrap: anywhere;
}

.pv-username-text {
  overflow-wrap: anywhere;
}

.pv-username-input {
  width: 100%;
  font-size: 18px;
  font-weight: 700;
}

.pv-user-id {
  margin: 0;
  font-size: 13px;
  color: var(--oc-text-dim);
}

.pv-bio {
  position: relative;
  margin-top: var(--oc-space-sm);
  padding-right: 36px;
}

.pv-bio-edit {
  position: absolute;
  top: 0;
  right: 0;
}

.pv-bio-empty {
  margin: 0;
  color: var(--oc-text-dim);
  font-size: 13px;
  font-style: italic;
}

.pv-bg-edit {
  position: absolute;
  right: var(--oc-space-sm);
  bottom: var(--oc-space-sm);
}

/* 统一图标按钮：半透明 overlay 底，hover 加深 */
.pv-icon-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  padding: 0;
  border: none;
  border-radius: 8px;
  background-color: var(--oc-overlay);
  color: var(--oc-text);
  font-size: 14px;
  cursor: pointer;
  opacity: 0.7;
  transition: opacity 0.15s ease, filter 0.15s ease;
}

.pv-icon-btn:hover {
  opacity: 1;
  filter: brightness(80%);
}

/* 头像上的全圆覆盖按钮：悬浮头像时淡入 */
.pv-icon-cover {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  border-radius: 50%;
  font-size: 20px;
  opacity: 0;
}

.pv-avatar:hover .pv-icon-cover,
.pv-icon-cover:focus-visible {
  opacity: 1;
}

.pv-file-input {
  display: none;
}

.pv-detail-list {
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.pv-detail-row {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
}

.pv-detail-label {
  flex-shrink: 0;
  color: var(--oc-text-dim);
  font-size: 13px;
}

.pv-detail-value {
  margin: 0;
  font-size: 14px;
  text-align: right;
  overflow-wrap: anywhere;
}

/* 简介渲染区基础样式（markdown-it 输出的标签用 :deep 命中） */
.pv-markdown {
  font-size: 14px;
  line-height: 1.6;
  overflow-wrap: anywhere;
}

.pv-markdown :deep(p) {
  margin: 0 0 8px;
}

.pv-markdown :deep(p:last-child) {
  margin-bottom: 0;
}

.pv-markdown :deep(h1),
.pv-markdown :deep(h2),
.pv-markdown :deep(h3),
.pv-markdown :deep(h4),
.pv-markdown :deep(h5),
.pv-markdown :deep(h6) {
  margin: 12px 0 8px;
  line-height: 1.3;
}

.pv-markdown :deep(h1) {
  font-size: 18px;
}

.pv-markdown :deep(h2) {
  font-size: 16px;
}

.pv-markdown :deep(h3),
.pv-markdown :deep(h4),
.pv-markdown :deep(h5),
.pv-markdown :deep(h6) {
  font-size: 14px;
}

.pv-markdown :deep(ul),
.pv-markdown :deep(ol) {
  margin: 8px 0;
  padding-left: 24px;
}

.pv-markdown :deep(code) {
  padding: 1px 5px;
  border: 1px solid var(--oc-border);
  border-radius: 4px;
  background-color: var(--oc-surface-2);
  font-family: inherit;
  font-size: 13px;
}

.pv-markdown :deep(pre) {
  margin: 8px 0;
  padding: 12px;
  border: 1px solid var(--oc-border);
  border-radius: 8px;
  background-color: var(--oc-field);
  overflow: auto;
}

.pv-markdown :deep(pre code) {
  padding: 0;
  border: none;
  background: none;
}

.pv-markdown :deep(blockquote) {
  margin: 8px 0;
  padding: 4px 12px;
  border-left: 3px solid var(--oc-accent);
  background-color: var(--oc-accent-wash);
  color: var(--oc-text-dim);
}

.pv-markdown :deep(a) {
  color: var(--oc-accent);
}

.pv-markdown :deep(img) {
  max-width: 100%;
}

.pv-markdown :deep(hr) {
  border: none;
  border-top: 1px solid var(--oc-border);
}

.pv-markdown :deep(table) {
  border-collapse: collapse;
  margin: 8px 0;
}

.pv-markdown :deep(th),
.pv-markdown :deep(td) {
  padding: 4px 8px;
  border: 1px solid var(--oc-border);
}
</style>
