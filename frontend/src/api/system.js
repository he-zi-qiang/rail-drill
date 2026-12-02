// M3 系统管理：角色与权限、部门与岗位、操作日志
import http from './http'

export const getRoles = () => http.get('/system/roles')
export const updateRole = (id, data) => http.put(`/system/roles/${id}`, data)
export const getMenuTree = () => http.get('/system/menus')
export const getRoleMenus = (id) => http.get(`/system/roles/${id}/menus`)
export const saveRoleMenus = (id, menuIds) => http.put(`/system/roles/${id}/menus`, { menuIds })
export const getMyMenus = () => http.get('/system/my-menus')

export const getDeptTree = () => http.get('/system/depts/tree')
export const createDept = (data) => http.post('/system/depts', data)
export const updateDept = (id, data) => http.put(`/system/depts/${id}`, data)
export const deleteDept = (id) => http.delete(`/system/depts/${id}`)
export const getPosts = () => http.get('/system/posts')
export const updatePost = (id, data) => http.put(`/system/posts/${id}`, data)
export const getUsers = () => http.get('/system/users')

export const getOperLogs = (params) => http.get('/system/oper-logs', { params })
export const getOperLogModules = () => http.get('/system/oper-logs/modules')
