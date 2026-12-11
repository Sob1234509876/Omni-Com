<script setup lang="ts">
import { onMounted, ref } from "vue";
import { useI18n } from "vue-i18n";
import ProfileView from "../components/ProfileView.vue";
import { showError } from "../errors";
import { useSessionStore } from "../stores/session";

const { t } = useI18n();
const session = useSessionStore();
const loading = ref(true);

onMounted(async () => {
  try {
    await session.refreshUser();
  } catch (error) {
    showError(error);
  } finally {
    loading.value = false;
  }
});
</script>

<template>
  <p v-if="loading" class="me-hint">{{ t("osa.common.loading") }}</p>
  <ProfileView v-else-if="session.user !== null" :user="session.user" :editable="true" />
</template>

<style scoped>
/* page-area 是 flex 容器：根元素靠 auto 外边距居中，自带 margin 会盖掉容器给的居中 */
.me-hint {
  margin: auto;
  text-align: center;
  opacity: 0.7;
}
</style>
