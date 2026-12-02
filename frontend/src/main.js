import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import 'element-plus/dist/index.css'
import './styles/index.css'

import App from './App.vue'
import router from './router'

const app = createApp(App)

// 菜单配置按名称引用图标，原型阶段全局注册全部图标
for (const [name, comp] of Object.entries(ElementPlusIconsVue)) {
  app.component(name, comp)
}

app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })

// 接口返回的业务错误（{code, msg}）已由 api/http.js 统一提示或跳转登录，这里只拦下不再重复报错；其他异常照常输出
const isApiError = (e) => e && typeof e === 'object' && 'code' in e && 'msg' in e
app.config.errorHandler = (err, inst, info) => {
  if (!isApiError(err)) console.error(err, info)
}
window.addEventListener('unhandledrejection', (e) => {
  if (isApiError(e.reason)) e.preventDefault()
})
app.mount('#app')
