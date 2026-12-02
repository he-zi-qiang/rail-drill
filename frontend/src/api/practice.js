// UC-26 题库练习与错题本（学员）
import http from './http'

export const getPracticeKps = () => http.get('/practice/knowledge-points')
// data: { kpId?, qType?, count?, mode?: 'WRONG' }
export const createPracticeSession = (data) => http.post('/practice/sessions', data)
// data: { questionId, answer, sessionId? }
export const submitPracticeAnswer = (data) => http.post('/practice/answers', data)
export const getWrongBook = (params) => http.get('/practice/wrong-book', { params })
export const syncWrongBook = () => http.post('/practice/wrong-book/sync')
export const setWrongMastered = (id, mastered) => http.put(`/practice/wrong-book/${id}/mastered`, { mastered })
export const removeWrong = (id) => http.delete(`/practice/wrong-book/${id}`)
export const getPracticeStats = () => http.get('/practice/stats')
