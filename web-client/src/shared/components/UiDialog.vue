<script setup lang="ts">
import { useI18n } from "vue-i18n";

const open = defineModel<boolean>("open", { required: true });

const props = defineProps<{
  title: string;
  /** normal = 默认的 480px 卡片；wide = 近全宽的大对话框，内容区约 80vh 高、可滚动（放编辑器这类重型内容） */
  size?: "normal" | "wide";
  /** 进行中：点遮罩不再关闭，避免请求还没返回就把对话框收起、丢掉正在提交的内容 */
  busy?: boolean;
}>();

const emit = defineEmits<{
  confirm: [];
  cancel: [];
}>();

const { t } = useI18n();

function confirm(): void {
  open.value = false;
  emit("confirm");
}

function cancel(): void {
  if (props.busy === true) return;
  open.value = false;
  emit("cancel");
}
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="ui-dialog-overlay" @click.self="cancel">
      <div
        class="ui-dialog"
        :class="{ 'ui-dialog-wide': size === 'wide' }"
        role="dialog"
        :aria-label="title"
      >
        <p class="ui-dialog-title">{{ title }}</p>
        <div class="ui-dialog-body">
          <slot />
        </div>
        <div class="ui-dialog-actions">
          <!-- 操作区可整体替换（插槽暴露 confirm / cancel）；缺省是通用的「取消 / 确认」 -->
          <slot name="actions" :confirm="confirm" :cancel="cancel">
            <button class="ui-dialog-button" type="button" @click="cancel">
              {{ t("shell.dialog.cancel") }}
            </button>
            <button class="ui-dialog-button ui-dialog-danger" type="button" @click="confirm">
              {{ t("shell.dialog.confirm") }}
            </button>
          </slot>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.ui-dialog-overlay {
  position: fixed;
  inset: 0;
  display: grid;
  place-items: center;
  background-color: var(--oc-overlay);
  backdrop-filter: blur(3px);
  z-index: 2000;
}

.ui-dialog {
  width: 480px;
  max-width: calc(100vw - 64px);
  padding: var(--oc-space-md) var(--oc-space-sm) var(--oc-space-sm);
  background-color: var(--oc-surface-2);
  border: 1px solid var(--oc-border);
  border-radius: var(--oc-radius);
  box-shadow: var(--oc-shadow-2);
}

.ui-dialog-title {
  position: relative;
  margin: 0 0 var(--oc-space-md);
  padding-bottom: 12px;
  text-align: center;
  color: var(--oc-accent);
}

.ui-dialog-title::after {
  content: "";
  position: absolute;
  bottom: 0;
  left: 50%;
  width: 40px;
  height: 2px;
  transform: translateX(-50%);
  background: linear-gradient(90deg, transparent, var(--oc-accent), transparent);
  border-radius: 1px;
}

/* 宽版：近全宽的大对话框。内容区约 80vh 高、可滚动；矮屏下自动收窄，
   把标题和操作按钮留在视口内 */
.ui-dialog-wide {
  width: min(1100px, 92vw);
}

.ui-dialog-wide .ui-dialog-body {
  height: min(80vh, calc(100vh - 200px));
  overflow: auto;
}

.ui-dialog-body {
  margin-bottom: var(--oc-space-md);
  text-align: center;
  overflow-wrap: anywhere;
}

.ui-dialog-actions {
  display: flex;
  justify-content: center;
  gap: var(--oc-space-sm);
}

.ui-dialog-button {
  padding: 8px var(--oc-space-md);
  border: none;
  border-radius: 8px;
  background: none;
  color: var(--oc-text);
  font-family: inherit;
  font-size: 16px;
  text-align: center;
  cursor: pointer;
  transition: filter 0.15s ease;
}

.ui-dialog-button:hover:enabled {
  filter: brightness(75%);
}

.ui-dialog-danger {
  color: var(--oc-danger-text);
}
</style>
