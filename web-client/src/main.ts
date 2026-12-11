import { createPinia } from "pinia";
import { createApp } from "vue";
import App from "./App.vue";
import { i18n } from "./i18n";
import { router } from "./router";
import { useSettingsStore } from "./shell/settingsStore";
import "@fortawesome/fontawesome-free/css/all.min.css";
import "./shared/styles/tokens.css";
import "./shared/styles/global.css";

/* pinia 必须先于 router 安装：路由守卫里要用 store */
const pinia = createPinia();

/* 挂载前先应用主题（settingsStore 启动时从 localStorage 快照），
   避免首帧按默认配色渲染、store 就绪后才切换造成闪烁 */
document.documentElement.dataset.theme = useSettingsStore(pinia).theme;

createApp(App).use(pinia).use(i18n).use(router).mount("#app");
