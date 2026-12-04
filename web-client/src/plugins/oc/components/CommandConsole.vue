<script setup lang="ts">
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import type { OcCommandPayload, OcCommandType } from "../api/types";

/**
 * 命令控制台：类型下拉 + OcApiCommand 载荷槽位的逐字段输入（取最简方案：
 * 全字段常驻，空值省略），提交交由父页 sendCommand（JSON body）并负责回显/报错 toast。
 */
const emit = defineEmits<{
  submit: [type: OcCommandType, payload: OcCommandPayload];
}>();

const { t } = useI18n();

const COMMAND_TYPES: OcCommandType[] = [
  "move",
  "build",
  "produce",
  "attack",
  "attack-move",
  "train",
  "action",
  "transfer",
  "load",
  "unload",
  "portal",
  "board",
  "debark",
  "instruction-set",
  "instruction-cancel",
];

/** 数值槽位：JSON body 发 number（服务端 Jackson 直绑 Long/Double），其余发字符串 */
const NUMBER_FIELDS: SlotKey[] = [
  "entityId",
  "componentId",
  "sourceInventoryId",
  "targetInventoryId",
  "dimensionId",
  "x",
  "y",
  "rallyDimensionId",
  "rallyX",
  "rallyY",
  "loops",
  "intervalTicks",
];

/** 载荷槽位（type 下拉除外）的表单键：全部文本输入，提交时按槽位类型转换 */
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
  "actionName",
  "rallyDimensionId",
  "rallyX",
  "rallyY",
  "instructionName",
  "instructionMode",
  "itemTags",
  "loops",
  "intervalTicks",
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
  | "actionName"
  | "rallyDimensionId"
  | "rallyX"
  | "rallyY"
  | "instructionName"
  | "instructionMode"
  | "itemTags"
  | "loops"
  | "intervalTicks";

const commandType = ref<OcCommandType>("move");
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
  actionName: "",
  rallyDimensionId: "",
  rallyX: "",
  rallyY: "",
  instructionName: "",
  instructionMode: "",
  itemTags: "",
  loops: "",
  intervalTicks: "",
});

const slotsHint = computed(() =>
  t(`oc.command.slot.${commandType.value}`, { defaultValue: t("oc.command.emptySlots") }),
);

/** 空槽位省略；数值槽位转 number（非法数值丢弃并交服务端校验缺槽位报错） */
function submit(): void {
  const payload: OcCommandPayload = {};
  // 联合键逐字段写入 TS 推不出，退化为 Record 写入
  const record = payload as Record<string, unknown>;
  for (const field of FIELDS) {
    const raw = slotValues.value[field].trim();
    if (raw === "") continue;
    if (field === "itemTags") {
      // JSON 数组：逗号拆分
      const tags = raw
        .split(",")
        .map((tag) => tag.trim())
        .filter((tag) => tag !== "");
      if (tags.length > 0) payload.itemTags = tags;
    } else if (NUMBER_FIELDS.includes(field)) {
      const value = Number(raw);
      if (Number.isFinite(value)) {
        record[field] = value;
      }
    } else {
      record[field] = raw;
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
