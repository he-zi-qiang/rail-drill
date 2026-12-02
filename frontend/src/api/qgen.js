// M5 AI 智能出题
import http, { USE_MOCK, mock } from './http'
import { tasks, pendingQuestions, qgenStats } from '@/mock/qgen'

export const getTasks = () => (USE_MOCK ? mock(tasks) : http.get('/ai/question-tasks'))
export const createTask = (data) => http.post('/ai/question-tasks', data)
export const getTask = (taskId) => http.get(`/ai/question-tasks/${taskId}`)
export const getPendingQuestions = (taskId) => (USE_MOCK ? mock({ records: pendingQuestions, stats: qgenStats }) : http.get('/questions', { params: { source: 'AI', reviewStatus: 'PENDING', taskId } }))
// 审核：APPROVED（含修改后通过）或 REJECTED（须带原因）
export const reviewQuestion = (id, data) => (USE_MOCK ? mock({ id, ...data }) : http.put(`/questions/${id}/review`, data))
