<script setup lang="ts">
import { onMounted, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import UiButton from "../../../shared/components/UiButton.vue";
import UiCard from "../../../shared/components/UiCard.vue";
import UiInput from "../../../shared/components/UiInput.vue";
import { updateDetails } from "../api/profile";
import type { Gender } from "../api/types";
import { showError, showInfo } from "../errors";
import { useSessionStore } from "../stores/session";

/** 个人信息页：性别 + 生日；保存时两字段都传（未设置传 null），不需要旧密码 */
const { t } = useI18n();
const session = useSessionStore();

const gender = ref<Gender | "">("");
const birthday = ref("");
const busy = ref(false);

/**
 * 从 session 回填：仅在后端确实下发了字段时覆盖本地值
 * （undefined = 契约未返回，保留用户当前填写的草稿）。
 */
function syncFromUser(): void {
  const user = session.user;
  if (user === null) return;
  if (user.gender !== undefined) {
    gender.value = user.gender ?? "";
  }
  if (user.birthday !== undefined) {
    birthday.value = user.birthday ?? "";
  }
}

onMounted(() => {
  syncFromUser();
});

/* refreshUser 会整体替换 user 对象，替换后回填最新资料 */
watch(
  () => session.user,
  () => {
    syncFromUser();
  },
);

async function save(): Promise<void> {
  if (busy.value) return;
  busy.value = true;
  try {
    await updateDetails(session.jwt, {
      gender: gender.value === "" ? null : gender.value,
      birthday: birthday.value === "" ? null : birthday.value,
    });
    showInfo(t("osa.personal.saveSuccess"));
    await session.refreshUser();
    syncFromUser();
  } catch (error) {
    showError(error);
  } finally {
    busy.value = false;
  }
}
</script>

<template>
  <!-- 内容超高时依赖 page-area 的 overflow:auto 出滚动条，不隐藏溢出 -->
  <UiCard :title="t('osa.personal.title')">
    <div class="personal-form">
      <label class="personal-select">
        <span class="personal-label">{{ t("osa.personal.gender") }}</span>
        <select v-model="gender">
          <option value="">{{ t("osa.personal.unset") }}</option>
          <option value="male">{{ t("osa.personal.genderMale") }}</option>
          <option value="female">{{ t("osa.personal.genderFemale") }}</option>
          <option value="other">{{ t("osa.personal.genderOther") }}</option>
        </select>
      </label>
      <UiInput
        v-model="birthday"
        :label="t('osa.personal.birthday')"
        type="date"
      />
      <UiButton :disabled="busy" variant="primary" @click="save">
        {{ t("osa.personal.save") }}
      </UiButton>
    </div>
  </UiCard>
</template>

<style scoped>
.personal-form {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--oc-space-sm);
  margin-bottom: var(--oc-space-sm);
}

.personal-select {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 90%;
}

.personal-label {
  color: var(--oc-text);
  opacity: 0.7;
  font-size: 13px;
}

.personal-select select {
  height: 32px;
  padding: 0 8px;
  border: 1px solid var(--oc-border);
  border-radius: 0;
  background-color: var(--oc-field);
  color: var(--oc-text);
  font-family: inherit;
  font-size: 16px;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.personal-select select:focus-visible {
  outline: none;
  border-color: var(--oc-accent);
  box-shadow: 0 0 0 3px var(--oc-accent-soft);
}
</style>
