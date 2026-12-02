// M4 规章知识库问答
import http, { USE_MOCK, mock } from './http'
import { documents, clauseOf, qaSessions, qaMessages, quickQuestions, clauses } from '@/mock/kb'

export const getDocuments = () => (USE_MOCK ? mock(documents) : http.get('/kb/documents'))
export const uploadDocument = (formData) => http.post('/kb/documents', formData)
export const getClause = (clauseCode) => (USE_MOCK ? mock(clauseOf(clauseCode)) : http.get(`/kb/clauses/${encodeURIComponent(clauseCode)}`))
export const getChunks = (docId) => (USE_MOCK ? mock(Object.keys(clauses).map((c) => clauseOf(c))) : http.get(`/kb/documents/${docId}/chunks`))
export const getQaInit = () => (USE_MOCK ? mock({ sessions: qaSessions, messages: qaMessages, quickQuestions }) : http.get('/kb/qa/sessions'))
// SSE：POST /api/kb/qa/stream，事件 citations、delta、done、error
export const QA_STREAM_URL = '/api/kb/qa/stream'
