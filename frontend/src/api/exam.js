// M7 在线考试与阅卷
import http, { USE_MOCK, mock } from './http'
import { examRecord, questions, answers, marked } from '@/mock/exam'

export const startExam = (recordId) => (USE_MOCK ? mock({ record: examRecord, questions, answers, marked }) : http.post(`/exam-records/${recordId}/start`))
export const saveAnswers = (recordId, data) => (USE_MOCK ? mock({ savedAt: new Date().toLocaleTimeString('zh-CN', { hour12: false }) }) : http.put(`/exam-records/${recordId}/answers`, data))
export const reportSwitch = (recordId) => (USE_MOCK ? mock({ switchCount: examRecord.switchCount + 1, remain: examRecord.maxSwitch - examRecord.switchCount - 1 }) : http.post(`/exam-records/${recordId}/switch-events`))
export const submitExam = (recordId, data) => http.post(`/exam-records/${recordId}/submit`, data)
