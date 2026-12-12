import { ref } from "vue";
import { getI18n } from "../api/oc";

/**
 * 服务端内容语言包的客户端消费：GET /public/oc/i18n?lang= → 合并后的键值 map，
 * 存进模块级响应式 map。进入世界（enterWorld）按 vue-i18n 当前 locale 拉取
 * （zh* → zh-CN，其余 en-US），locale 切换时重拉。查不到的键显示键本身——
 * 类型键（oc.engine.entity.player 等）的正式展示路径是注册表条目的服务端解析
 * displayName，这层 map 兜底注册表之外的键（订单帧里的 unitName/actionName、
 * 载货/库存物品名等）。
 */

/** 键 → 显示文本；未拉取/键缺席时为空，消费方回退键本身 */
const texts = ref<Record<string, string>>({});

/** 当前已拉取的语言代码（null = 尚未拉取） */
let fetchedLang: string | null = null;

/** 拉取指定语言的内容文本并替换响应式 map（幂等：同语言不重复拉） */
export async function loadContentTexts(lang: string): Promise<void> {
  if (lang === fetchedLang) return;
  const bundle = await getI18n(lang);
  texts.value = bundle ?? {};
  fetchedLang = lang;
}

/** 登出/重置：清空 map 与语言标记 */
export function resetContentTexts(): void {
  texts.value = {};
  fetchedLang = null;
}

/** 键 → 显示文本（map 查不到显示键本身） */
export function contentText(key: string): string {
  return texts.value[key] ?? key;
}
