<script setup lang="ts">
import { ref } from "vue";
import { useI18n } from "vue-i18n";
import type { OcCommandPayload, OcInstruction } from "../api/types";

/** 指令面板：常驻指令列表 + INSTRUCTION_SET 创建表单 + 每行 INSTRUCTION_CANCEL */
defineProps<{
  instructions: OcInstruction[];
}>();

const emit = defineEmits<{
  create: [payload: OcCommandPayload];
  cancel: [name: string];
  refresh: [];
}>();

const { t } = useI18n();

const INSTRUCTION_MODES = ["TRANSFER", "KEEP_STOCKED"] as const;

const formName = ref("");
const formMode = ref<string>(INSTRUCTION_MODES[0]);
const formSource = ref("");
const formTarget = ref("");
const formAmount = ref("");
const formTags = ref("");
const formLoops = ref("0");
const formIntervalTicks = ref("0");

/** 表单 → INSTRUCTION_SET 载荷：数值槽位转 number，空槽位省略（服务端校验并报错） */
function submit(): void {
  const payload: OcCommandPayload = {
    instructionName: formName.value,
    instructionMode: formMode.value,
  };
  const source = Number(formSource.value.trim());
  if (formSource.value.trim() !== "" && Number.isFinite(source))
    payload.sourceInventoryId = source;
  const target = Number(formTarget.value.trim());
  if (formTarget.value.trim() !== "" && Number.isFinite(target))
    payload.targetInventoryId = target;
  if (formAmount.value.trim() !== "") payload.amount = formAmount.value.trim();
  const tags = formTags.value
    .split(",")
    .map((tag) => tag.trim())
    .filter((tag) => tag !== "");
  if (tags.length > 0) payload.itemTags = tags;
  // 生命周期槽位：number 输入，默认 0（无限轮 / 不限速），非负才发
  const loops = Number(formLoops.value.trim());
  if (Number.isFinite(loops) && loops >= 0) payload.loops = loops;
  const intervalTicks = Number(formIntervalTicks.value.trim());
  if (Number.isFinite(intervalTicks) && intervalTicks >= 0)
    payload.intervalTicks = intervalTicks;
  emit("create", payload);
}
</script>

<template>
  <div class="instruction-panel">
    <div class="instruction-panel-toolbar">
      <p class="instruction-panel-hint">
        {{
          instructions.length === 0
            ? t("oc.instruction.empty")
            : t("oc.entity.count", { n: instructions.length })
        }}
      </p>
      <button class="instruction-panel-refresh" type="button" @click="emit('refresh')">
        {{ t("oc.instruction.refresh") }}
      </button>
    </div>
    <ul class="instruction-panel-list">
      <li v-for="instruction in instructions" :key="instruction.name">
        <span class="instruction-panel-name">{{ instruction.name }}</span>
        <span class="instruction-panel-meta">
          {{ instruction.mode }} · {{ instruction.sourceInventoryId }} →
          {{ instruction.targetInventoryId }} · {{ instruction.amount }}
        </span>
        <span v-if="instruction.itemWhiteList.length > 0" class="instruction-panel-meta">
          {{ t("oc.instruction.whitelist") }}: {{ instruction.itemWhiteList.join(", ") }}
        </span>
        <button
          class="instruction-panel-cancel"
          type="button"
          @click="emit('cancel', instruction.name)"
        >
          {{ t("oc.instruction.cancel") }}
        </button>
      </li>
    </ul>
    <form class="instruction-panel-form" @submit.prevent="submit">
      <p class="instruction-panel-form-title">{{ t("oc.instruction.createTitle") }}</p>
      <input
        v-model="formName"
        class="instruction-panel-input"
        type="text"
        :placeholder="t('oc.instruction.namePlaceholder')"
      />
      <select v-model="formMode" class="instruction-panel-input">
        <option v-for="mode in INSTRUCTION_MODES" :key="mode" :value="mode">
          {{ mode }}
        </option>
      </select>
      <input
        v-model="formSource"
        class="instruction-panel-input"
        type="text"
        :placeholder="t('oc.instruction.sourcePlaceholder')"
      />
      <input
        v-model="formTarget"
        class="instruction-panel-input"
        type="text"
        :placeholder="t('oc.instruction.targetPlaceholder')"
      />
      <input
        v-model="formAmount"
        class="instruction-panel-input"
        type="text"
        :placeholder="t('oc.instruction.amountPlaceholder')"
      />
      <input
        v-model="formTags"
        class="instruction-panel-input"
        type="text"
        :placeholder="t('oc.instruction.tagsPlaceholder')"
      />
      <input
        v-model="formLoops"
        class="instruction-panel-input"
        type="number"
        min="0"
        :placeholder="t('oc.instruction.loopsPlaceholder')"
      />
      <input
        v-model="formIntervalTicks"
        class="instruction-panel-input"
        type="number"
        min="0"
        :placeholder="t('oc.instruction.intervalPlaceholder')"
      />
      <button class="instruction-panel-create" type="submit">
        {{ t("oc.instruction.create") }}
      </button>
    </form>
  </div>
</template>

<style scoped>
.instruction-panel {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.instruction-panel-toolbar {
  display: flex;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
}

.instruction-panel-hint {
  margin: 0;
  color: var(--oc-text-dim);
  font-size: 13px;
}

.instruction-panel-refresh,
.instruction-panel-cancel,
.instruction-panel-create {
  padding: 4px 12px;
  border: 1px solid var(--oc-border);
  border-radius: 6px;
  background: none;
  color: var(--oc-text);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
}

.instruction-panel-refresh:hover,
.instruction-panel-cancel:hover,
.instruction-panel-create:hover {
  filter: brightness(75%);
}

.instruction-panel-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
  max-height: 200px;
  margin: 0;
  padding: 0;
  overflow-y: auto;
  list-style: none;
}

.instruction-panel-list li {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 12px;
  align-items: center;
  padding: 6px 10px;
  border: 1px solid var(--oc-hairline);
  border-radius: 6px;
  background-color: var(--oc-surface-2);
}

.instruction-panel-name {
  color: var(--oc-accent);
  font-size: 14px;
}

.instruction-panel-meta {
  color: var(--oc-text-dim);
  font-size: 12px;
}

.instruction-panel-cancel {
  margin-left: auto;
  color: var(--oc-toast-text);
}

.instruction-panel-form {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
  padding-top: 8px;
  border-top: 1px solid var(--oc-hairline);
}

.instruction-panel-form-title {
  grid-column: 1 / -1;
  margin: 0;
  color: var(--oc-text-dim);
  font-size: 13px;
}

.instruction-panel-input {
  width: 100%;
  height: 32px;
  padding: 0 8px;
  border: 1px solid var(--oc-border);
  border-radius: 6px;
  background-color: var(--oc-field);
  color: var(--oc-text);
  font-family: inherit;
  font-size: 14px;
}

.instruction-panel-input:focus-visible {
  outline: none;
  border-color: var(--oc-accent);
  box-shadow: 0 0 0 3px var(--oc-accent-soft);
}

.instruction-panel-create {
  grid-column: 1 / -1;
  justify-self: center;
  padding: 6px 24px;
}
</style>
