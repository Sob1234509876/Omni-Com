<script setup lang="ts">
import {
  computed,
  defineAsyncComponent,
  nextTick,
  onMounted,
  ref,
  watch,
} from "vue";
import { useI18n } from "vue-i18n";
import { MdPreview } from "md-editor-v3";
import "md-editor-v3/lib/preview.css";
import { endpoints } from "../api/endpoints";
import { ApiError, withCacheBust } from "../api/client";
import {
  getBio,
  getBackgroundUrl,
  updateAvatar,
  updateProfile,
  uploadBackground,
} from "../api/profile";
import { showError, showInfo } from "../errors";
import { useSessionStore } from "../stores/session";
import {
  hasEchartsBlock,
  hasMermaidBlock,
  mdHeadingId,
  useMdLanguage,
  useMdTheme,
} from "./bio-editor";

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

/* 地址已带 ?id=，cache-bust 由 withCacheBust 统一用 & 接（avatarBust 为 0 = 不加） */
const avatarSrc = computed(() => {
  const base = session.baseUrl || window.location.origin;
  return withCacheBust(
    `${base}${endpoints.publicAvatar}?id=${props.user.id}`,
    avatarBust.value,
  );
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

/* ---- 简介（Markdown）：这里只存原文，展示交给 MdPreview，编辑走懒加载的 BioEditorDialog ---- */
const bioText = ref<string | null>(null);
/** 每次换介绍文本就 +1，作为 MdPreview 的 key 强制重新挂载（mermaid / echarts 是否启用在挂载时定死） */
const bioRevision = ref(0);
const editorOpen = ref(false);

/** 编辑器块只在本人点开编辑时才下载 */
const BioEditorDialog = defineAsyncComponent(
  () => import("./BioEditorDialog.vue"),
);

const mdTheme = useMdTheme();
const mdLanguage = useMdLanguage();
const headingId = mdHeadingId("osa-bio-preview");

/* mermaid / echarts 体积大且仍走 CDN：只有正文确实写了对应代码块才放行加载 */
const noMermaid = computed(() => !hasMermaidBlock(bioText.value ?? ""));
const noEcharts = computed(() => !hasEchartsBlock(bioText.value ?? ""));

/** 空串 / 全空白与"没有介绍"同样展示占位文案 */
function applyBio(text: string | null): void {
  bioText.value = text === null || text.trim() === "" ? null : text;
  bioRevision.value += 1;
}

async function loadBio(): Promise<void> {
  try {
    applyBio(await getBio(props.user.id));
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) {
      applyBio(null);
      return;
    }
    showError(error);
  }
}

/* ---- 背景图（404 = 无背景，回退页面默认背景） ---- */
const bgBust = ref(Date.now());
const hasBackground = ref(false);
const bgBusy = ref(false);
const backgroundInput = ref<HTMLInputElement | null>(null);

/* getBackgroundUrl 的结果已带 ?id=，cache-bust 必须用 & 接（拼成 ?t= 会让服务端把
   "<id>?t=<bust>" 整串当 id 解析，转 long 报错） */
const backgroundUrl = computed(() =>
  withCacheBust(getBackgroundUrl(props.user.id), bgBust.value),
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
  const labelKeys = { male: "genderMale", female: "genderFemale", other: "genderOther" } as const;
  return t(`osa.profileView.${labelKeys[gender]}`);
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
            @click="editorOpen = true"
          >
            <i class="fa-solid fa-pen"></i>
          </button>
          <!-- 介绍由 MdPreview 渲染：库默认关闭原生 HTML（markdown-it html:false），
               公式、代码块等扩展的标记都由库自己生成 -->
          <div v-if="bioText !== null" class="pv-markdown">
            <MdPreview
              :key="bioRevision"
              class="osa-md-theme osa-md-preview"
              :model-value="bioText"
              :theme="mdTheme"
              :language="mdLanguage"
              :no-mermaid="noMermaid"
              :no-echarts="noEcharts"
              :md-heading-id="headingId"
              :code-style-reverse="false"
            />
          </div>
          <p v-else class="pv-bio-empty">
            {{ t("osa.profileView.bioPlaceholder") }}
          </p>
        </div>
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
    <!-- 修改背景：整个资料页的右下角（贴着背景图，而非 profile 卡片） -->
    <button
      v-if="editable"
      type="button"
      class="pv-icon-btn pv-bg-edit"
      :title="t('osa.profileView.editBackground')"
      @click="pickBackground"
    >
      <i class="fa-solid fa-pen"></i>
    </button>
    <!-- 介绍编辑器：懒加载块，只有本人且点开编辑时才渲染；保存成功经 saved 回传新原文 -->
    <BioEditorDialog
      v-if="editable && editorOpen"
      v-model:open="editorOpen"
      :initial-text="bioText ?? ''"
      @saved="applyBio"
    />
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
  /* 修改背景按钮的定位锚点：按钮挂在组件根上，贴整页右下角 */
  position: relative;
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
  /* 简介只有一行或为空时，右上角的修改按钮会和卡片右下角的背景按钮叠在一起
     （两个都是铅笔图标，叠住后分不清）：留出最小高度把两者上下错开 */
  min-height: 44px;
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
  /* 组件根（即资料页整体）的右下角，盖在背景图上 */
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

/* 简介渲染区（MdPreview 的输出用 :deep 命中）。选择器都带上库的 .md-editor-preview：既压过库主题
   自带的同名元素规则（不靠样式加载先后），又沿用卡片原有的紧凑排版。颜色不在这里写，
   由 bio-editor.css 的 --md-theme-* → --oc-* 变量映射跟随三套主题。 */
.pv-markdown :deep(.md-editor-preview) {
  font-size: 14px;
  word-break: normal;
  overflow-wrap: anywhere;
}

.pv-markdown :deep(.md-editor-preview p) {
  margin: 0 0 8px;
}

/* 末尾一个块不留底边距，贴齐卡片内边距 */
.pv-markdown :deep(.md-editor-preview > :last-child) {
  margin-bottom: 0;
}

.pv-markdown :deep(.md-editor-preview h1),
.pv-markdown :deep(.md-editor-preview h2),
.pv-markdown :deep(.md-editor-preview h3),
.pv-markdown :deep(.md-editor-preview h4),
.pv-markdown :deep(.md-editor-preview h5),
.pv-markdown :deep(.md-editor-preview h6) {
  margin: 12px 0 8px;
  line-height: 1.3;
}

.pv-markdown :deep(.md-editor-preview h1) {
  font-size: 18px;
}

.pv-markdown :deep(.md-editor-preview h2) {
  font-size: 16px;
}

.pv-markdown :deep(.md-editor-preview h3),
.pv-markdown :deep(.md-editor-preview h4),
.pv-markdown :deep(.md-editor-preview h5),
.pv-markdown :deep(.md-editor-preview h6) {
  font-size: 14px;
}

.pv-markdown :deep(.md-editor-preview ul),
.pv-markdown :deep(.md-editor-preview ol) {
  margin: 8px 0;
  padding-left: 24px;
}

.pv-markdown :deep(.md-editor-preview li) {
  margin: 0;
}

/* 行内代码（代码块里的 pre > code 不算，由库主题负责底色与高亮） */
.pv-markdown :deep(.md-editor-preview :not(pre) > code) {
  padding: 1px 5px;
  border: 1px solid var(--oc-border);
  border-radius: 4px;
  background-color: var(--oc-surface-2);
  color: inherit;
  font-family: inherit;
  font-size: 13px;
}

/* 代码块：外壳（标题栏 + 折叠）与内部字体收紧到卡片的字号 */
.pv-markdown :deep(.md-editor-preview .md-editor-code) {
  margin: 8px 0;
}

.pv-markdown :deep(.md-editor-preview .md-editor-code pre code) {
  font-family: inherit;
  font-size: 13px;
}

.pv-markdown :deep(.md-editor-preview blockquote) {
  margin: 8px 0;
  padding: 4px 12px;
  line-height: 1.6;
  border-left: 3px solid var(--oc-accent);
  background-color: var(--oc-accent-wash);
  color: var(--oc-text-dim);
}

.pv-markdown :deep(.md-editor-preview table) {
  border-collapse: collapse;
  margin: 8px 0;
}

.pv-markdown :deep(.md-editor-preview th),
.pv-markdown :deep(.md-editor-preview td) {
  padding: 4px 8px;
}

/* 块级公式：外边距收紧；过长时在卡片内横向滚动，不撑破卡片（纵向裁掉，避免多出一条纵向滚动条） */
.pv-markdown :deep(.md-editor-katex-block) {
  margin: 8px 0;
}

.pv-markdown :deep(.katex-display) {
  overflow-x: auto;
  overflow-y: hidden;
}
</style>
