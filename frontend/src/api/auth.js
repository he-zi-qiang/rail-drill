// M3 用户与权限：登录、用户管理（路径见规划文档 10.3 节；原型阶段读 mock）
import http, { USE_MOCK, mock } from './http'
import { demoUsers } from '@/mock/users'
import { deptTree, roleList, postList } from '@/mock/system'

export const login = (data) => http.post('/auth/login', data)
export const logoutApi = () => http.post('/auth/logout')
export const getUsers = () => http.get('/system/users')
export const createUser = (data) => http.post('/system/users', data)
export const setUserStatus = (id, status) => http.put(`/system/users/${id}/status`, null, { params: { status } })
export const getDepts = () => http.get('/system/depts')
export const getDeptTree = () => (USE_MOCK ? mock(deptTree) : http.get('/system/depts/tree'))
export const getRoles = () => (USE_MOCK ? mock(roleList) : http.get('/system/roles'))
export const getPosts = () => (USE_MOCK ? mock(postList) : http.get('/system/posts'))
export const assignRoleMenus = (roleId, menuIds) => http.put(`/system/roles/${roleId}/menus`, menuIds)
