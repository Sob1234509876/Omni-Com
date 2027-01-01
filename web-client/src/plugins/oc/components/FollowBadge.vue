<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted } from "vue";
import { useI18n } from "vue-i18n";
import { showInfo } from "../errors";
import { creativeEnabled } from "../game/creative";
import { followId, resumeFollow, startFollow, stopFollow } from "../game/follow";
import { displayNameOfType } from "../game/registry";
import { entities, selectedIds } from "../game/state";

/**
 * 视角跟随的顶部状态条 + F 键：
 * - 跟随中显示「跟随：单位名」，右侧 × 停止；提示文字说明移动视角或按 F 取消；
 * - F：跟随当前选中的第一个实体；已跟某个单位时再按 = 取消（若选中了另一个实体则切过去）；
 *   没有选中任何实体且未跟随时给一条提示；
 * - 旅行地图 / 对话框打开时、输入框聚焦时、世界页被 KeepAlive 移出 DOM 时不抢 F；
 *   带 Ctrl/Alt/Meta 的 F（如浏览器查找）不处理。
 */
const { t } = useI18n();

const following = computed(() => {
  const id = followId.value;
  return id !== null && entities.has(id);
});

const followedName = computed(() => {
  const id = followId.value;
  if (id === null) return "";
  const entity = entities.get(id);
  return entity === undefined ? "" : displayNameOfType(entity.typeName);
});

/** 当前选中的第一个实体（跳过建筑/传送门）；没有 = null */
function firstSelectedEntity(): number | null {
  for (const id of selectedIds.value) {
    if (entities.has(id)) return id;
  }
  return null;
}

function onKeyDown(event: KeyboardEvent): void {
  if (event.repeat || event.ctrlKey || event.metaKey || event.altKey) return;
  if (event.key.toLowerCase() !== "f") return;
  // 世界页已失活（KeepAlive 把 .oc-game 移出 DOM）或在模态浮层里时不抢 F
  if (document.querySelector(".oc-game") === null) return;
  if (
    document.querySelector(".travel-map") !== null ||
    document.querySelector(".ui-dialog") !== null ||
    document.querySelector(".travel-dialog") !== null
  ) {
    return;
  }
  const target = event.target;
  if (
    target instanceof HTMLInputElement ||
    target instanceof HTMLTextAreaElement ||
    (target instanceof HTMLElement && target.isContentEditable)
  ) {
    return;
  }
  event.preventDefault();
  const selected = firstSelectedEntity();
  if (followId.value !== null && (selected === null || followId.value === selected)) {
    stopFollow();
    return;
  }
  if (selected === null) {
    showInfo(t("oc.game.follow.noSelection"));
    return;
  }
  startFollow(selected);
}

onMounted(() => {
  window.addEventListener("keydown", onKeyDown);
});

onBeforeUnmount(() => {
  window.removeEventListener("keydown", onKeyDown);
  // 离开世界页：清掉跟随状态（含旅行地图暂停标记），下次进世界不会带着旧目标
  stopFollow();
  resumeFollow();
});
</script>

<template>
  <div
    v-if="following"
    class="follow-badge"
    :style="{ top: creativeEnabled ? '34px' : '8px' }"
  >
    <i class="fa-solid fa-crosshairs"></i>
    <span class="follow-badge-name">{{ t("oc.game.follow.badge", { name: followedName }) }}</span>
    <span class="follow-hint">{{ t("oc.game.follow.hint") }}</span>
    <button
      type="button"
      class="follow-close"
      :title="t('oc.game.follow.stop')"
      :aria-label="t('oc.game.follow.stop')"
      @click="stopFollow"
    >
      <i class="fa-solid fa-xmark"></i>
    </button>
  </div>
</template>

<style scoped>
.follow-badge {
  position: absolute;
  left: 50%;
  transform: translateX(-50%);
  z-index: 16;
  display: flex;
  align-items: center;
  gap: 6px;
  max-width: min(560px, calc(100vw - 420px));
  padding: 3px 7px 3px 10px;
  border: 1px solid var(--oc-accent);
  border-radius: 999px;
  background-color: rgb(16 16 16 / 78%);
  color: var(--oc-text);
  font-size: 11px;
  white-space: nowrap;
  pointer-events: none;
}

.follow-badge > i {
  color: var(--oc-accent);
}

.follow-badge-name {
  overflow: hidden;
  text-overflow: ellipsis;
  font-weight: bold;
  color: var(--oc-accent);
}

.follow-hint {
  color: var(--oc-text-dim);
}

.follow-close {
  pointer-events: auto;
  flex-shrink: 0;
  width: 18px;
  height: 18px;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: var(--oc-text-dim);
  font-size: 10px;
  cursor: pointer;
}

.follow-close:hover {
  color: var(--oc-warn-text);
  background-color: rgb(255 255 255 / 8%);
}
</style>
