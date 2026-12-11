<script setup lang="ts">
import { onMounted, ref, watch } from "vue";
import { useI18n } from "vue-i18n";
import { useRoute } from "vue-router";
import type { OsaUserView } from "../api/types";
import { getPublicProfile } from "../api/profile";
import ProfileView from "../components/ProfileView.vue";
import { showError } from "../errors";

const { t } = useI18n();
const route = useRoute();

const user = ref<OsaUserView | null>(null);
const missing = ref(false);

async function load(): Promise<void> {
  const id = route.params.id;
  missing.value = false;
  user.value = null;
  if (typeof id !== "string" || !/^\d+$/.test(id)) {
    missing.value = true;
    return;
  }
  try {
    user.value = await getPublicProfile(id);
  } catch {
    missing.value = true;
  }
}

onMounted(() => {
  load().catch(showError);
});

watch(
  () => route.params.id,
  () => {
    load().catch(showError);
  },
);
</script>

<template>
  <p v-if="missing" class="user-hint">{{ t("osa.user.notFound") }}</p>
  <ProfileView v-else-if="user !== null" :user="user" :editable="false" />
</template>

<style scoped>
/* page-area 是 flex 容器：根元素靠 auto 外边距居中，自带 margin 会盖掉容器给的居中 */
.user-hint {
  margin: auto;
  text-align: center;
  opacity: 0.7;
}
</style>
