<script setup lang="ts">
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import type { OcCommandPayload, OcCommandType } from "../api/types";

/**
 * 命令控制台：类型下拉 + 13 个 @RequestParam 载荷槽位的逐字段输入（取最简方案：
 * 全字段常驻，空值省略），提交交由父页 sendCommand 并负责回显/报错 toast。
 */
const emit = defineEmits<{
  submit: [type: OcCommandType, payload: OcCommandPayload];
}>();

const { t } = useI18n();

const COMMAND_TYPES: OcCommandType[] = [
  "MOVE",
  "BUILD",
  "PRODUCE",
  "ATTACK",
  "TRANSFER",
  "LOAD",
  "UNLOAD",
  "PORTAL",
  "INSTRUCTION_SET",
  "INSTRUCTION_CANCEL",
];

/** 载荷槽位（type 下拉除外）的表单键：全部文本输入，值直传 */
const FIELDS: SlotKey[] = [
  "entityId",
  "componentId",
  "sourceInventoryId",
  "targetInventoryId",
  "recipeName",
  "amount",
  "dimensionId",
  "x",
  "y",
  "instructionName",
  "instructionMode",
  "itemTags",
];

type SlotKey =
  | "entityId"
  | "componentId"
  | "sourceInventoryId"
  | "targetInventoryId"
  | "recipeName"
  | "amount"
  | "dimensionId"
  | "x"
  | "y"
  | "instructionName"
  | "instructionMode"
  | "itemTags";

const commandType = ref<OcCommandType>("MOVE");
const slotValues = ref<Record<SlotKey, string>>({
  entityId: "",
  componentId: "",
  sourceInventoryId: "",
  targetInventoryId: "",
  recipeName: "",
  amount: "",
  dimensionId: "",
  x: "",
  y: "",
  instructionName: "",
  instructionMode: "",
  itemTags: "",
});

const slotsHint = computed(() =>
  t(`oc.command.slot.${commandType.value}`, { defaultValue: t("oc.command.emptySlots") }),
);

/** 空槽位省略；数值字段直传原始字符串（服务端解析并给出明确报错） */
function submit(): void {
  const payload: OcCommandPayload = {};
  for (const field of FIELDS) {
    const raw = slotValues.value[field].trim();
    if (raw === "") continue;
    if (field === "itemTags") {
      // 重复 itemTags= 多值：逗号拆分
      const tags = raw
        .split(",")
        .map((tag) => tag.trim())
        .filter((tag) => tag !== "");
      if (tags.length > 0) payload.itemTags = tags;
    } else {
      payload[field] = raw;
    }
  }
  emit("submit", commandType.value, payload);
}
</script>

<template>
  <div class="command-console">
    <label class="command-console-type">
      <span class="command-console-label">{{ t("oc.command.type") }}</span>
      <select v-model="commandType" class="command-console-select">
        <option v-for="type in COMMAND_TYPES" :key="type" :value="type">
          {{ type }}
        </option>
      </select>
    </label>
    <p class="command-console-hint">
      {{ t("oc.command.slotsHint", { slots: slotsHint }) }}
    </p>
    <div class="command-console-grid">
      <label
        v-for="field in FIELDS"
        :key="field"
        class="command-console-field"
      >
        <span class="command-console-label">
          {{ t(`oc.command.field.${field}`) }}
        </span>
        <input
          v-model="slotValues[field]"
          class="command-console-input"
          type="text"
        />
      </label>
    </div>
    <button class="command-console-send" type="button" @click="submit">
      {{ t("oc.command.send") }}
    </button>
  </div>
</template>

<style scoped>
.command-console {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.command-console-type {
  display: flex;
  flex-direction: column;
  gap: 4px;
  max-width: 280px;
}

.command-console-label {
  color: var(--oc-text-dim);
  font-size: 12px;
}

.command-console-select,
.command-console-input {
  height: 32px;
  padding: 0 8px;
  border: 1px solid var(--oc-border);
  border-radius: 6px;
  background-color: var(--oc-field);
  color: var(--oc-text);
  font-family: inherit;
  font-size: 14px;
}

.command-console-select:focus-visible,
.command-console-input:focus-visible {
  outline: none;
  border-color: var(--oc-accent);
  box-shadow: 0 0 0 3px var(--oc-accent-soft);
}

.command-console-hint {
  margin: 0;
  color: var(--oc-text-dim);
  font-size: 12px;
  overflow-wrap: anywhere;
}

.command-console-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px 12px;
}

.command-console-field {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.command-console-send {
  align-self: center;
  padding: 8px 32px;
  border: 1px solid var(--oc-accent);
  border-radius: 8px;
  background-color: var(--oc-accent);
  color: #ffffff;
  font-family: inherit;
  font-size: 15px;
  cursor: pointer;
  transition: filter 0.15s ease;
}

.command-console-send:hover {
  filter: brightness(88%);
}
</style>
