// M6 题库与组卷
import http, { USE_MOCK, mock } from './http'
import { knowledgeTree, questionList, questionStats } from '@/mock/question'
import { practiceSession, practiceKps } from '@/mock/practice'

export const getKnowledgeTree = () => (USE_MOCK ? mock(knowledgeTree) : http.get('/knowledge-points/tree'))
export const getQuestions = (params) => (USE_MOCK ? mock({ records: questionList, total: questionStats.total, stats: questionStats }) : http.get('/questions', { params }))
export const createQuestion = (data) => http.post('/questions', data)
export const getPractice = (params) => (USE_MOCK ? mock({ session: practiceSession, kps: practiceKps }) : http.get('/practice/next', { params }))
