import { defineStore } from 'pinia'
import { demoUsers, roleDefaultUser, findUser } from '@/mock/users'
import { roleMenus } from '@/mock/menus'
import { ROLES } from '@/utils/dict'
import { login as apiLogin } from '@/api/auth'

const STORAGE_KEY = 'rail-drill-session'

function readSession() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    return raw ? JSON.parse(raw) : null
  } catch (e) {
    return null
  }
}
function writeSession(data) {
  try {
    if (data) localStorage.setItem(STORAGE_KEY, JSON.stringify(data))
    else localStorage.removeItem(STORAGE_KEY)
  } catch (e) {
    /* 隐私模式等场景下忽略 */
  }
}

export const useUserStore = defineStore('user', {
  state: () => {
    const s = readSession()
    return {
      token: s ? s.token : '',
      userId: s ? s.userId : '',
      role: s ? s.role : '',
      realName: s ? s.realName : ''
    }
  },
  getters: {
    isLogin: (state) => !!state.token,
    user: (state) => { const d = demoUsers.find((u) => u.id === state.userId); return d ? { ...d, realName: state.realName || d.realName } : null },
    roleLabel: (state) => (ROLES[state.role] ? ROLES[state.role].label : ''),
    menus: (state) => roleMenus[state.role] || []
  },
  actions: {
    persist() {
      writeSession(this.token ? { token: this.token, userId: this.userId, role: this.role, realName: this.realName } : null)
    },
    // 原型：按用户名登录（不校验密码）。接入 M3 后改为 POST /api/auth/login。
    loginByUsername(username) {
      const u = findUser(username)
      if (!u) return false
      this.token = 'proto-' + u.id + '-' + Date.now()
      this.userId = u.id
      this.role = u.roles[0]
      this.persist()
      return true
    },
    // 真实登录：POST /api/auth/login
    async login(username, password) {
      const r = await apiLogin({ username, password })
      this.token = r.token
      this.userId = String(r.user.id)
      this.role = r.user.roles[0]
      this.realName = r.user.realName
      this.persist()
      return true
    },
    // 开发演示：用该角色的演示账号登录（仅开发环境；演示账号见 README）
    async switchRole(role) {
      if (!ROLES[role]) return false
      const u = findUser(roleDefaultUser[role])
      return this.login(u.username, import.meta.env.VITE_DEMO_PASSWORD || 'Rail@2026')
    },
    logout() {
      this.realName = ''
      this.token = ''
      this.userId = ''
      this.role = ''
      this.persist()
    }
  }
})
