<script setup lang="ts">
import { computed, ref } from "vue";
import { useI18n } from "vue-i18n";
import UiButton from "../../../shared/components/UiButton.vue";
import UiCard from "../../../shared/components/UiCard.vue";
import UiInput from "../../../shared/components/UiInput.vue";
import { updateEmail, updatePassword } from "../api/profile";
import { showError, showInfo } from "../errors";
import { useSessionStore } from "../stores/session";

/** 安全页：修改邮箱 / 修改密码 两个独立表单，空值禁用提交按钮 */
const { t } = useI18n();
const session = useSessionStore();

const emailOldPassword = ref("");
const email = ref("");
const emailBusy = ref(false);

const passwordOldPassword = ref("");
const newPassword = ref("");
const passwordBusy = ref(false);

const emailFormValid = computed(
  () => emailOldPassword.value !== "" && email.value.trim() !== "",
);
const passwordFormValid = computed(
  () => passwordOldPassword.value !== "" && newPassword.value !== "",
);

async function submitEmail(): Promise<void> {
  if (!emailFormValid.value || emailBusy.value) return;
  emailBusy.value = true;
  try {
    await updateEmail(session.jwt, {
      oldPassword: emailOldPassword.value,
      email: email.value.trim(),
    });
    showInfo(t("osa.security.emailSuccess"));
    emailOldPassword.value = "";
    email.value = "";
    await session.refreshUser();
  } catch (error) {
    showError(error);
  } finally {
    emailBusy.value = false;
  }
}

async function submitPassword(): Promise<void> {
  if (!passwordFormValid.value || passwordBusy.value) return;
  passwordBusy.value = true;
  try {
    await updatePassword(session.jwt, {
      oldPassword: passwordOldPassword.value,
      newPassword: newPassword.value,
    });
    showInfo(t("osa.security.passwordSuccess"));
    passwordOldPassword.value = "";
    newPassword.value = "";
  } catch (error) {
    showError(error);
  } finally {
    passwordBusy.value = false;
  }
}
</script>

<template>
  <div class="security-page">
    <UiCard :title="t('osa.security.emailTitle')">
      <form class="security-form" @submit.prevent="submitEmail">
        <UiInput
          v-model="emailOldPassword"
          :label="t('osa.security.oldPassword')"
          type="password"
        />
        <UiInput
          v-model="email"
          :label="t('osa.security.newEmail')"
          type="email"
        />
        <UiButton
          :disabled="!emailFormValid || emailBusy"
          variant="primary"
          type="submit"
        >
          {{ t("osa.security.emailSubmit") }}
        </UiButton>
      </form>
    </UiCard>
    <UiCard :title="t('osa.security.passwordTitle')">
      <form class="security-form" @submit.prevent="submitPassword">
        <UiInput
          v-model="passwordOldPassword"
          :label="t('osa.security.oldPassword')"
          type="password"
        />
        <UiInput
          v-model="newPassword"
          :label="t('osa.security.newPassword')"
          type="password"
        />
        <UiButton
          :disabled="!passwordFormValid || passwordBusy"
          variant="primary"
          type="submit"
        >
          {{ t("osa.security.passwordSubmit") }}
        </UiButton>
      </form>
    </UiCard>
  </div>
</template>

<style scoped>
.security-page {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--oc-space-md);
}

.security-form {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--oc-space-sm);
  margin-bottom: var(--oc-space-sm);
}
</style>
