// 从 Vue 核心库导入 createApp 工厂函数，用于创建 Vue 应用实例
import { createApp } from 'vue'
// 导入 Element Plus UI 组件库（提供卡片、进度条、表格、上传、弹窗等企业级组件）
import ElementPlus from 'element-plus'
// 导入 Element Plus 的全局默认 CSS 样式表，不引入会导致组件无样式错乱
import 'element-plus/dist/index.css'
// 导入根组件 App.vue
import App from './App.vue'

// 创建 Vue 实例 -> 全局注册 ElementPlus 插件 -> 挂载到 index.html 中 id="app" 的 DOM 容器上
createApp(App).use(ElementPlus).mount('#app')