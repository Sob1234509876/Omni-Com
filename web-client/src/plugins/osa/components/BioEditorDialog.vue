<script setup lang="ts">
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import { MdEditor } from "md-editor-v3";
import type { ToolbarNames } from "md-editor-v3";
import "md-editor-v3/lib/style.css";
import UiButton from "../../../shared/components/UiButton.vue";
import UiDialog from "../../../shared/components/UiDialog.vue";
import { deleteBio, uploadBio } from "../api/profile";
import { showError, showInfo } from "../errors";
import { useSessionStore } from "../stores/session";
import { mdHeadingId, useMdLanguage, useMdTheme } from "./bio-editor";

/**
 * 介绍编辑对话框：ProfileView 用 defineAsyncComponent 懒加载本组件，只有点开编辑时才下载编辑器。
 * 保存：内容非空走现有的上传端点（文本包成 bio.md）；清空则走删除端点。
 * 成功后 emit saved 交回 ProfileView 更新展示；失败则对话框不关、草稿不丢。
 */
const props = defineProps<{
  /** 打开时灌入编辑器的当前介绍原文 */
  initialText: string;
}>();

const open = defineModel<boolean>("open", { required: true });

const emit = defineEmits<{
  /** 保存成功：text 为新的介绍原文，清空时为 null */
  saved: [text: string | null];
}>();

/** 服务端上限（OsaServerUpdateService.BIO_MAX_SIZE = 256 * 1024 字节）；超过在客户端拦下，不发请求 */
const BIO_MAX_BYTES = 256 * 1024;

/** 上传时的文件名（服务端另按 <id>.md 落盘，这里只是 multipart 里的文件名） */
const BIO_FILE_NAME = "bio.md";

/** 没有图片上传端点，去掉图片按钮；其余工具保持库默认 */
const TOOLBARS_EXCLUDE: Array<ToolbarNames> = ["image"];

const { t } = useI18n();
const session = useSessionStore();
const mdTheme = useMdTheme();
const mdLanguage = useMdLanguage();
const headingId = mdHeadingId("osa-bio-editor");

/* 本组件随对话框每次打开重新创建，草稿直接取初始值 */
const draft = ref(props.initialText);
const busy = ref(false);
const tooLarge = computed(() => new Blob([draft.value]).size > BIO_MAX_BYTES);

function cancel(): void {
  open.value = false;
}

/** 粘贴 / 拖入图片会触发上传流程，但并没有上传端点：明说一声，而不是没反应 */
function rejectImageUpload(): void {
  showInfo(t("osa.profileView.bioNoImageUpload"));
}

async function save(): Promise<void> {
  if (busy.value || tooLarge.value) return;
  const text = draft.value;
  const cleared = text.trim() === "";
  busy.value = true;
  try {
    if (cleared) {
      await deleteBio(session.jwt);
    } else {
      await uploadBio(
        session.jwt,
        new File([text], BIO_FILE_NAME, { type: "text/markdown" }),
      );
    }
    emit("saved", cleared ? null : text);
    showInfo(
      t(cleared ? "osa.profileView.bioCleared" : "osa.profileView.bioSuccess"),
    );
    open.value = false;
  } catch (error) {
    /* 失败：对话框不关、草稿不动，用户改完可以再保存 */
    showError(error);
  } finally {
    busy.value = false;
  }
}
</script>

<template>
  <UiDialog
    v-model:open="open"
    :title="t('osa.profileView.bioEditTitle')"
    size="wide"
    :busy="busy"
  >
    <div class="bio-editor">
      <!-- 介绍由本人编写：库默认关闭原生 HTML（markdown-it html:false），这里只管编辑与预览 -->
      <MdEditor
        v-model="draft"
        class="osa-md-theme osa-md-editor"
        :theme="mdTheme"
        :language="mdLanguage"
        :toolbars-exclude="TOOLBARS_EXCLUDE"
        :md-heading-id="headingId"
        :code-style-reverse="false"
        :placeholder="t('osa.profileView.bioEditorPlaceholder')"
        :on-save="save"
        :on-upload-img="rejectImageUpload"
        no-upload-img
        auto-focus
      />
    </div>
    <template #actions>
      <p v-if="tooLarge" class="bio-editor-hint">
        {{ t("osa.profileView.bioTooLarge") }}
      </p>
      <UiButton :disabled="busy" @click="cancel">
        {{ t("shell.dialog.cancel") }}
      </UiButton>
      <UiButton variant="primary" :disabled="busy || tooLarge" @click="save">
        {{ t("osa.profileView.bioSave") }}
      </UiButton>
    </template>
  </UiDialog>
</template>

<style scoped>
/* 对话框内容区默认居中对齐，编辑器这里一律靠左，并撑满内容区 */
.bio-editor {
  height: 100%;
  text-align: left;
}

/* 编辑器高度交给内容区（库默认写死 500px） */
.bio-editor :deep(.osa-md-editor) {
  height: 100%;
}

/* 输入区字体跟壳层保持一致（库默认换成它自己的等宽字体栈） */
.bio-editor :deep(.md-editor .cm-scroller) {
  font-family: inherit;
}

/* 超限提示：占住操作按钮左侧的剩余宽度 */
.bio-editor-hint {
  flex: 1;
  margin: 0;
  text-align: left;
  font-size: 13px;
  color: var(--oc-warn-text);
}
</style>
