// 工作台：按当前登录角色返回统计卡片、待办、趋势与提示（后端实时统计）
import http from './http'

export const getDashboard = () => http.get('/dashboard')
