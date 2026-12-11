import MarkdownIt from "markdown-it";

/**
 * markdown-it 单例：html:false 把内嵌 HTML 全部转义（防 XSS），
 * linkify 开启后裸 URL 自动成链接。全站 bio 渲染共用这一份实例。
 */
const md = new MarkdownIt({ html: false, linkify: true });

/** Markdown 文本 → HTML 字符串（结果交给 v-html 渲染，样式见 ProfileView 的 .pv-markdown） */
export function renderMarkdown(text: string): string {
  return md.render(text);
}
