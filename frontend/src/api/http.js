import axios from 'axios'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import router from '@/router'

// 原型阶段默认读 src/mock 数据；后端就绪后在 .env.local 写 VITE_USE_MOCK=false 切换为真实接口。
export const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false'

// 统一 axios 实例：所有请求走 /api（开发时由 Vite 代理到 8080，部署时由 Nginx 反代）。
const http = axios.create({
  baseURL: '/api',
  timeout: 15000
})

http.interceptors.request.use((config) => {
  const store = useUserStore()
  if (store.token) {
    config.headers.Authorization = 'Bearer ' + store.token
  }

  return config
})

// 统一返回 R<T>{code, msg, data}：code=0 取 data；错误码处理见规划文档 10.2 节。
http.interceptors.response.use(
  (resp) => {
    const body = resp.data
    if (!body || typeof body.code === 'undefined') return body
    if (body.code === 0) return body.data
    if (body.code === 20001 || body.code === 20002) {
      useUserStore().logout()
      router.replace({ path: '/login', query: { redirect: router.currentRoute.value.fullPath } })
    } else {
      ElMessage.error(body.msg || '操作失败')
    }
    return Promise.reject(body)
  },
  (error) => {
    const status = error.response && error.response.status
    if (status === 409) {
      // 演练轮次冲突：交由演练页同步会话，不在此弹窗
      return Promise.reject(error.response.data)
    }
    if (status === 429) {
      ElMessage.warning('调用过于频繁，请稍后再试')
    } else {
      ElMessage.error('网络异常或服务暂不可用')
    }
    return Promise.reject(error)
  }
)

// 原型 mock：返回深拷贝，模拟少量网络延迟
export function mock(data, delay = 0) {
  const copy = JSON.parse(JSON.stringify(data))
  return delay ? new Promise((r) => setTimeout(() => r(copy), delay)) : Promise.resolve(copy)
}

export default http
