<template>
  <el-container class="layout">
    <!-- 左侧菜单：按当前角色显示（原型数据见 src/mock/menus.js） -->
    <el-aside :width="collapsed ? '64px' : '228px'" class="aside" :class="{ 'is-mobile-open': mobileOpen }">
      <div class="brand" @click="router.push('/dashboard')">
        <img :src="logo" alt="" class="brand-logo" />
        <div v-show="!collapsed" class="brand-text">
          <div class="brand-name">城轨应急演练考核系统</div>
          <div class="brand-sub">Rail Emergency Drill</div>
        </div>
      </div>
      <el-scrollbar class="menu-scroll">
        <el-menu
          :default-active="activePath"
          :collapse="collapsed"
          :collapse-transition="false"
          router
          background-color="transparent"
          text-color="#c3cbd9"
          active-text-color="#ffffff"
          class="side-menu"
          @select="mobileOpen = false"
        >
          <template v-for="(m, i) in store.menus" :key="i">
            <el-menu-item v-if="m.path" :index="m.path">
              <el-icon><component :is="m.icon" /></el-icon>
              <template #title>{{ m.title }}</template>
            </el-menu-item>
            <el-menu-item-group v-else>
              <template #title><span class="group-title">{{ m.group }}</span></template>
              <el-menu-item v-for="it in m.items" :key="it.path" :index="it.path">
                <el-icon><component :is="it.icon" /></el-icon>
                <template #title>{{ it.title }}</template>
              </el-menu-item>
            </el-menu-item-group>
          </template>
        </el-menu>
      </el-scrollbar>
      <div v-show="!collapsed" class="aside-foot">
        <span class="sim-dot"></span>教学模拟数据 · 桌面推演
      </div>
    </el-aside>
    <div v-if="mobileOpen" class="mask" @click="mobileOpen = false"></div>

    <el-container class="right">
      <el-header class="header" height="56px">
        <div class="flex">
          <el-button text class="icon-btn hide-mobile" @click="collapsed = !collapsed">
            <el-icon :size="18"><component :is="collapsed ? 'Expand' : 'Fold'" /></el-icon>
          </el-button>
          <el-button text class="icon-btn show-mobile" @click="mobileOpen = true">
            <el-icon :size="18"><Menu /></el-icon>
          </el-button>
          <el-breadcrumb separator="/" class="hide-mobile">
            <el-breadcrumb-item>{{ store.roleLabel }}端</el-breadcrumb-item>
            <el-breadcrumb-item>{{ route.meta.title }}</el-breadcrumb-item>
          </el-breadcrumb>
          <span class="show-mobile mobile-title">{{ route.meta.title }}</span>
        </div>

        <div class="header-right">
          <el-dropdown trigger="click" @command="onSwitchRole">
            <div class="role-switch">
              <span class="role-switch-label hide-mobile">当前角色</span>
              <el-tag :type="ROLES[store.role]?.tag" effect="dark" size="small" round>{{ store.roleLabel }}</el-tag>
              <el-icon><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <div class="dd-tip">角色切换（原型演示用）</div>
                <el-dropdown-item v-for="r in ROLE_ORDER" :key="r" :command="r" :disabled="r === store.role">
                  <span class="dd-role">{{ ROLES[r].label }}</span>
                  <span class="dd-code">{{ r }}</span>
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>

          <el-badge :value="unread" :hidden="!unread" class="msg-badge hide-mobile">
            <el-button text circle class="icon-btn" @click="openMsgs"><el-icon :size="18"><Bell /></el-icon></el-button>
          </el-badge>

          <el-dropdown trigger="click" @command="onUserCmd">
            <div class="user-box">
              <el-avatar :size="30" class="avatar">{{ store.user?.realName?.slice(0, 1) }}</el-avatar>
              <div class="user-meta hide-mobile">
                <div class="user-name">{{ store.user?.realName }}<span class="user-acc">（{{ store.user?.username }}）</span></div>
                <div class="user-dept">{{ deptPost }}</div>
              </div>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="msg"><el-icon><Bell /></el-icon>站内消息</el-dropdown-item>
                <el-dropdown-item command="logout" divided><el-icon><SwitchButton /></el-icon>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="main">
        <router-view :key="route.fullPath + store.role" />
      </el-main>
    </el-container>
      <el-drawer v-model="msgOpen" title="站内消息" size="380px">
      <div class="msg-ops"><el-button size="small" :disabled="!unread" @click="readAll">全部标为已读</el-button></div>
      <el-empty v-if="!msgs.length" description="暂无消息" />
      <div v-for="m in msgs" :key="m.id" :class="['msg-item', !m.readFlag && 'unread']" @click="readOne(m)">
        <div class="msg-title"><span v-if="!m.readFlag" class="dot" />{{ m.title }}</div>
        <div class="msg-content">{{ m.content }}</div>
        <div class="msg-time">{{ m.createTime }}</div>
      </div>
    </el-drawer>
</el-container>
</template>

<script setup>
import { computed, ref, onMounted, onBeforeUnmount, watch } from 'vue'
import http from '@/api/http'
import { logoutApi } from '@/api/auth'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { ROLES, ROLE_ORDER, DEPTS, POSTS } from '@/utils/dict'
import logo from '@/assets/logo.svg'

const store = useUserStore()
const route = useRoute()
const router = useRouter()
const collapsed = ref(false)
const mobileOpen = ref(false)

const activePath = computed(() => route.path)
const deptPost = computed(() => {
  const u = store.user
  if (!u) return ''
  const parts = [DEPTS[u.deptId]]
  if (u.remark) parts.push(u.remark)
  else if (u.postId) parts.push(POSTS[u.postId])
  return parts.join(' · ')
})

// 等新角色登录完成再跳转，否则工作台会先用旧角色的令牌取数
async function onSwitchRole(role) {
  try { await store.switchRole(role) } catch (e) { return }
  ElMessage.success(`已切换为「${ROLES[role].label}」演示账号，菜单已更新`)
  router.push('/dashboard')
}

function onUserCmd(cmd) {
  if (cmd === 'logout') {
    logoutApi().catch(() => {})
    store.logout()
    router.push('/login')
  } else {
    openMsgs()
  }
}

// 站内消息：报名审批结果、发证、证书到期提醒等
const unread = ref(0)
const msgs = ref([])
const msgOpen = ref(false)
async function loadMsgs() {
  if (!store.isLogin) return
  try { const r = await http.get('/messages'); unread.value = r.unread; msgs.value = r.list } catch (e) { /* 忽略 */ }
}
async function openMsgs() { await loadMsgs(); msgOpen.value = true }
async function readOne(m) { if (!m.readFlag) { await http.put(`/messages/${m.id}/read`); await loadMsgs() } }
async function readAll() { await http.put('/messages/read-all'); await loadMsgs() }
let msgTimer
onMounted(() => { loadMsgs(); msgTimer = setInterval(loadMsgs, 60000) })
onBeforeUnmount(() => clearInterval(msgTimer))
watch(() => store.userId, loadMsgs)
</script>

<style scoped>
.msg-ops { text-align: right; margin-bottom: 8px; }
.msg-item { padding: 10px 4px; border-bottom: 1px solid #f0f0f0; cursor: pointer; }
.msg-item.unread .msg-title { font-weight: 600; }
.msg-title { display: flex; align-items: center; gap: 6px; }
.msg-title .dot { width: 6px; height: 6px; border-radius: 50%; background: #f56c6c; display: inline-block; }
.msg-content { font-size: 13px; color: #606266; margin: 4px 0; }
.msg-time { font-size: 12px; color: #909399; }

.layout {
  height: 100vh;
}
.aside {
  background: var(--rd-side);
  display: flex;
  flex-direction: column;
  transition: width 0.2s;
  overflow: hidden;
  z-index: 20;
}
.brand {
  height: 56px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 16px;
  cursor: pointer;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
  flex-shrink: 0;
}
.brand-logo {
  width: 30px;
  height: 30px;
  flex-shrink: 0;
}
.brand-name {
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  white-space: nowrap;
  letter-spacing: 0.5px;
}
.brand-sub {
  color: #7f8aa3;
  font-size: 11px;
  white-space: nowrap;
}
.menu-scroll {
  flex: 1;
}
.side-menu {
  border-right: none;
  padding: 6px 0;
}
.side-menu :deep(.el-menu-item) {
  height: 42px;
  line-height: 42px;
  margin: 2px 10px;
  border-radius: 6px;
  padding-left: 14px !important;
}
.side-menu.el-menu--collapse :deep(.el-menu-item) {
  margin: 2px 8px;
  padding-left: 14px !important;
}
.side-menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.06) !important;
}
.side-menu :deep(.el-menu-item.is-active) {
  background: var(--rd-side-active) !important;
  color: #fff;
}
.side-menu :deep(.el-menu-item-group__title) {
  padding: 12px 0 4px 24px !important;
}
.group-title {
  color: #6b7790;
  font-size: 12px;
  letter-spacing: 1px;
}
.aside-foot {
  color: #7f8aa3;
  font-size: 12px;
  padding: 12px 18px;
  border-top: 1px solid rgba(255, 255, 255, 0.06);
  white-space: nowrap;
  display: flex;
  align-items: center;
  gap: 6px;
}
.sim-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #f59e0b;
}
.right {
  min-width: 0;
}
.header {
  background: #fff;
  border-bottom: 1px solid var(--rd-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 16px 0 8px;
}
.icon-btn {
  color: var(--rd-text-2);
}
.header-right {
  display: flex;
  align-items: center;
  gap: 18px;
}
.role-switch {
  display: flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  padding: 4px 10px;
  border: 1px dashed #c9d3e3;
  border-radius: 16px;
  background: #f7f9fc;
}
.role-switch-label {
  font-size: 12px;
  color: var(--rd-text-3);
}
.dd-tip {
  font-size: 12px;
  color: var(--rd-text-3);
  padding: 6px 16px 4px;
}
.dd-role {
  min-width: 72px;
  display: inline-block;
}
.dd-code {
  font-size: 11px;
  color: var(--rd-text-3);
  font-family: Menlo, monospace;
}
.msg-badge :deep(.el-badge__content) {
  top: 6px;
  right: 10px;
}
.user-box {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
}
.avatar {
  background: var(--rd-primary);
  color: #fff;
  font-size: 14px;
}
.user-name {
  font-size: 13px;
  font-weight: 600;
  line-height: 18px;
}
.user-acc {
  font-weight: 400;
  color: var(--rd-text-3);
}
.user-dept {
  font-size: 12px;
  color: var(--rd-text-3);
  line-height: 16px;
}
.main {
  padding: 0;
  overflow: auto;
}
.show-mobile {
  display: none;
}
.mobile-title {
  font-weight: 600;
}
.mask {
  display: none;
}

@media (max-width: 768px) {
  .aside {
    position: fixed;
    left: 0;
    top: 0;
    bottom: 0;
    width: 228px !important;
    transform: translateX(-100%);
    transition: transform 0.2s;
  }
  .aside.is-mobile-open {
    transform: translateX(0);
  }
  .mask {
    display: block;
    position: fixed;
    inset: 0;
    background: rgba(0, 0, 0, 0.35);
    z-index: 15;
  }
  .hide-mobile {
    display: none !important;
  }
  .show-mobile {
    display: inline-flex;
  }
  .header-right {
    gap: 10px;
  }
}
</style>
