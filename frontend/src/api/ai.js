// M8 AI 调用网关：日志与故障演示开关（仅系统管理员）
import http, { USE_MOCK, mock } from './http'
import { faultSwitches, circuit, aiStats, logs } from '@/mock/ai'

export const getAiLogs = (params) => (USE_MOCK ? mock({ records: logs, total: 428, stats: aiStats, circuit }) : http.get('/ai/logs', { params }))
export const getFaultSwitches = () => (USE_MOCK ? mock(faultSwitches) : http.get('/ai/config/fault'))
export const setFaultSwitch = (data) => (USE_MOCK ? mock(data) : http.put('/ai/config/fault', data))
