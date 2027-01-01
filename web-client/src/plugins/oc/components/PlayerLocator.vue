<script setup lang="ts">
import { ref } from "vue";
import { useI18n } from "vue-i18n";
import { ApiError } from "../api/client";
import { getPlayerEntity } from "../api/oc";
import { subscribe } from "../composables/event-bus";
import { gameCamera } from "../game/camera";
import { stopFollow } from "../game/follow";
import { bootstrap, currentDimensionId, pendingCenter, switchDimension } from "../game/state";
import { showError, showInfo } from "../errors";

/**
 * 左下角玩家定位按钮（圆形，OSA 头像风格；oc 插件拿不到 OSA 用户 id，按约定用
 * fa-user 占位）：GET /private/oc/player/entity 拿 avatar 实体的位置与维度 ——
 * 200 相机瞬移过去（维度不同则一并切过去）；404 = 实体尚未生成给提示；网络错误走
 * showError。样式与 WorldTools 覆盖层同族（紧挨其竖排右侧）。
 */
const { t } = useI18n();

const busy = ref(false);

async function locate(): Promise<void> {
  if (busy.value) return;
  busy.value = true;
  try {
    const result = await getPlayerEntity();
    // 契约的 dimension 是字符串：优先按维度名对上 bootstrap 列表，纯数字字符串再按 id 兜底
    const dimensions = bootstrap.value?.dimensions ?? [];
    const target =
      dimensions.find((dimension) => dimension.name === result.dimension) ??
      dimensions.find((dimension) => String(dimension.id) === result.dimension);
    if (target !== undefined && target.id !== currentDimensionId.value) {
      switchDimension(target.id);
      subscribe(target.id); // WS 收窄订阅维度（WorldTools.chooseDimension 同款两步，断线重连也会自动补发）
    }
    pendingCenter.value = false; // 用户显式定位到已知坐标，不等 spawn 居中逻辑再覆盖
    stopFollow(); // 定位 = 手动把视角挪走，退出跟随
    gameCamera.teleportTo(result.x, result.y);
    showInfo(t("oc.game.locator.done", { x: result.x, y: result.y }));
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) {
      // 契约：404 description "Player entity not found" = avatar 实体尚未生成，友好提示而非报错
      showInfo(t("oc.game.locator.notSpawned"));
      return;
    }
    showError(error);
  } finally {
    busy.value = false;
  }
}
</script>

<template>
  <button
    type="button"
    class="player-locator"
    :title="t('oc.game.locator.title')"
    :disabled="busy"
    @click="locate"
  >
    <i :class="busy ? 'fa-solid fa-spinner fa-spin' : 'fa-solid fa-user'"></i>
  </button>
</template>

<style scoped>
/* 圆形（border-radius: 50%），其余配色沿用 tool-button / 覆盖层同款 --oc-* 变量 */
.player-locator {
  position: absolute;
  left: 72px;
  bottom: 24px;
  z-index: 25;
  width: 40px;
  height: 40px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--oc-border);
  border-radius: 50%;
  background-color: rgb(32 32 32 / 90%);
  color: var(--oc-text);
  font-size: 17px;
  cursor: pointer;
}

.player-locator:hover {
  color: var(--oc-accent);
  border-color: var(--oc-accent);
  background-color: var(--oc-accent-soft);
}

.player-locator:disabled {
  cursor: default;
  opacity: 0.7;
}
</style>
