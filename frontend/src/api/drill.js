// M1 AI 情景演练（何梓强）。第 14 周起默认调用真实后端；设置 VITE_M1M2_MOCK=true 可退回原型模拟数据。
// 提交一轮为 POST + SSE（事件 action、state、delta、done），由 DrillRun.vue 用 fetch 读取，不走 axios。
import http, { mock } from './http'
import { scripts, plannedScenes, myRecords, runs, reports } from '@/mock/drill'

export const USE_MOCK_M1 = import.meta.env.VITE_M1M2_MOCK === 'true'
// 演练中心：已发布剧本及本人练习次数、最高分、考核次数；“扩展场景（规划中）”为规划清单，保留静态数据
export const getScripts = () => (USE_MOCK_M1 ? mock({ scripts, plannedScenes }) : http.get('/drill/scripts').then((s) => ({ scripts: s, plannedScenes })))
export const getMyRecords = () => (USE_MOCK_M1 ? mock(myRecords) : http.get('/drill/records'))
export const startDrill = (data) => http.post('/drill/records', data)
export const getRun = (id) => (USE_MOCK_M1 ? mock(runs[id] || runs['1852']) : http.get(`/drill/records/${id}`))
export const finishDrill = (id) => http.post(`/drill/records/${id}/finish`)
export const getReport = (id) => (USE_MOCK_M1 ? mock(reports[id] || reports['1840']) : http.get(`/drill/records/${id}/report`))
export const confirmDrill = (id, data) => http.put(`/drill/records/${id}/confirm`, data)
export const TURN_STREAM_URL = (id) => `/api/drill/records/${id}/turns`
