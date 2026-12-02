// M2 培训计划与资格证（何梓强）。第 14 周起默认调用真实后端；设置 VITE_M1M2_MOCK=true 可退回原型模拟数据。
import http, { mock } from './http'
import { plans, enrolls, certificates } from '@/mock/cert'

const M = import.meta.env.VITE_M1M2_MOCK === 'true'
export const getPlans = () => (M ? mock(plans) : http.get('/training-plans'))
export const getEnrolls = (params) => (M ? mock(enrolls) : http.get('/enrolls', { params }))
export const auditEnroll = (id, data) => (M ? mock({ id, ...data }) : http.put(`/enrolls/${id}/audit`, data))
export const getCertificates = (params) => (M ? mock(certificates) : http.get('/certificates', { params }))
export const evaluate = (data) => http.post('/certificates/evaluate', data)
export const revokeCert = (id, data) => http.put(`/certificates/${id}/revoke`, data)
export const scanExpiring = () => http.post('/certificates/scan')
