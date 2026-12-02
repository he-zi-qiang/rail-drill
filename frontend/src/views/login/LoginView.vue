<template>
  <div class="login">
    <section class="intro">
      <div class="intro-brand">
        <img :src="logo" alt="" />
        <span>城轨应急演练考核系统</span>
      </div>
      <h1>AI 陪练 · 规则评分 · 教员确认</h1>
      <p class="lead">面向城轨车站站务员、行车值班员、值班站长的应急处置培训考核闭环平台。</p>
      <ul class="features">
        <li>
          <el-icon><VideoPlay /></el-icon>
          <div><b>AI 情景演练</b><span>AI 扮演乘客与行车调度员，状态机推进剧情，扣分附预案条款原文</span></div>
        </li>
        <li>
          <el-icon><ChatDotRound /></el-icon>
          <div><b>规章知识库问答</b><span>按条款检索作答，结论标注 [S1]～[S5] 出处，库外问题直接拒答</span></div>
        </li>
        <li>
          <el-icon><Timer /></el-icon>
          <div><b>在线考试与阅卷</b><span>服务端计时、答案暂存、超时自动交卷，简答题 AI 初评 + 教员复核</span></div>
        </li>
        <li>
          <el-icon><Medal /></el-icon>
          <div><b>资格评定与发证</b><span>理论及格且考核演练经确认达 80 分方可发证，到期前 30 天提醒</span></div>
        </li>
      </ul>
      <div class="intro-foot">本系统为桌面推演，不计入实战演练；站名与预案均为教学模拟数据。</div>
      <svg class="track" viewBox="0 0 600 120" preserveAspectRatio="none" aria-hidden="true">
        <rect x="0" y="96" width="600" height="6" fill="rgba(255,255,255,.18)" />
        <g fill="rgba(255,255,255,.14)">
          <rect x="40" y="40" width="200" height="50" rx="14" />
          <rect x="250" y="40" width="200" height="50" rx="10" />
        </g>
        <g fill="rgba(255,255,255,.28)">
          <rect x="60" y="52" width="36" height="18" rx="3" />
          <rect x="106" y="52" width="36" height="18" rx="3" />
          <rect x="152" y="52" width="36" height="18" rx="3" />
          <rect x="270" y="52" width="36" height="18" rx="3" />
          <rect x="316" y="52" width="36" height="18" rx="3" />
          <rect x="362" y="52" width="36" height="18" rx="3" />
        </g>
      </svg>
    </section>

    <section class="form-side">
      <div class="form-card">
        <h2>账号登录</h2>
        <p class="muted">请使用培训中心分配的账号登录</p>
        <el-form ref="formRef" :model="form" :rules="rules" size="large" @submit.prevent="onLogin">
          <el-form-item prop="username">
            <el-input v-model="form.username" placeholder="用户名" :prefix-icon="User" clearable />
          </el-form-item>
          <el-form-item prop="password">
            <el-input v-model="form.password" type="password" placeholder="密码" :prefix-icon="Lock" show-password />
          </el-form-item>
          <div class="row-between">
            <el-checkbox v-model="form.remember">记住用户名</el-checkbox>
            <span class="muted small">连续输错 5 次将锁定 15 分钟</span>
          </div>
          <el-button type="primary" class="submit" :loading="loading" native-type="submit">登 录</el-button>
        </el-form>

        <el-divider><span class="muted small">原型演示：按角色快捷进入</span></el-divider>
        <div class="quick">
          <button v-for="q in quick" :key="q.role" class="quick-item" type="button" @click="quickLogin(q.role)">
            <el-tag :type="ROLES[q.role].tag" size="small" effect="plain">{{ ROLES[q.role].label }}</el-tag>
            <span class="mono">{{ q.username }}</span>
          </button>
        </div>
        <p class="tip muted small">原型阶段不校验密码；演示账号统一密码见仓库 README“演示账号”一节。接入 M3 后按 BR-01 校验。</p>
      </div>
      <div class="copyright muted small">《软件工程系统实训》课程项目 · 轨道智能工程学院</div>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { ROLES } from '@/utils/dict'
import { login } from '@/api/auth'
import logo from '@/assets/logo.svg'

const store = useUserStore()
const route = useRoute()
const router = useRouter()
const formRef = ref()
const loading = ref(false)
const form = reactive({ username: 'stu01', password: '', remember: true })
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}
const quick = [
  { role: 'STUDENT', username: 'stu01' },
  { role: 'INSTRUCTOR', username: 'teacher01' },
  { role: 'TRAIN_ADMIN', username: 'train01' },
  { role: 'ADMIN', username: 'admin' },
  { role: 'DEPT_LEADER', username: 'leader01' }
]

function go() {
  const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/dashboard'
  router.replace(redirect)
}

async function onLogin() {
  await formRef.value.validate()
  loading.value = true
  try {
    await store.login(form.username, form.password)
    ElMessage.success('登录成功')
    go()
  } finally {
    loading.value = false
  }
}

async function quickLogin(role) {
  await store.switchRole(role)
  go()
}
</script>

<style scoped>
.login {
  min-height: 100vh;
  display: flex;
  background: #f4f6fa;
}
.intro {
  position: relative;
  flex: 1.15;
  background: linear-gradient(150deg, #13284d 0%, #1f5fbf 62%, #2f7be0 100%);
  color: #fff;
  padding: 56px 64px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.intro-brand {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 1px;
}
.intro-brand img {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  box-shadow: 0 0 0 2px rgba(255, 255, 255, 0.25);
}
.intro h1 {
  font-size: 34px;
  margin: 72px 0 12px;
  letter-spacing: 2px;
}
.lead {
  font-size: 15px;
  color: rgba(255, 255, 255, 0.82);
  margin: 0 0 36px;
}
.features {
  list-style: none;
  padding: 0;
  margin: 0;
  display: grid;
  gap: 18px;
  max-width: 560px;
}
.features li {
  display: flex;
  gap: 14px;
  align-items: flex-start;
}
.features .el-icon {
  font-size: 20px;
  background: rgba(255, 255, 255, 0.14);
  border-radius: 8px;
  padding: 8px;
  box-sizing: content-box;
  flex-shrink: 0;
}
.features b {
  display: block;
  font-size: 15px;
  margin-bottom: 3px;
}
.features span {
  font-size: 13px;
  color: rgba(255, 255, 255, 0.75);
  line-height: 1.6;
}
.intro-foot {
  margin-top: auto;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.6);
  position: relative;
  z-index: 1;
}
.track {
  position: absolute;
  right: -40px;
  bottom: 48px;
  width: 560px;
  height: 120px;
}
.form-side {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 40px 24px 24px;
}
.form-card {
  width: 100%;
  max-width: 400px;
  background: #fff;
  border-radius: 12px;
  border: 1px solid var(--rd-border);
  box-shadow: 0 10px 30px rgba(20, 34, 59, 0.06);
  padding: 34px 34px 22px;
}
.form-card h2 {
  margin: 0 0 6px;
  font-size: 22px;
}
.form-card > .muted {
  margin: 0 0 24px;
  font-size: 13px;
}
.row-between {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin: -4px 0 18px;
}
.small {
  font-size: 12px;
}
.submit {
  width: 100%;
  height: 42px;
  font-size: 15px;
  letter-spacing: 4px;
}
.quick {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 8px;
}
.quick-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  border: 1px solid var(--rd-border);
  background: #fafbfd;
  border-radius: 6px;
  padding: 7px 10px;
  cursor: pointer;
  color: var(--rd-text-2);
}
.quick-item:hover {
  border-color: var(--el-color-primary-light-5);
  background: var(--el-color-primary-light-9);
}
.tip {
  margin: 14px 0 0;
  line-height: 1.6;
}
.copyright {
  margin-top: 22px;
}
@media (max-width: 900px) {
  .intro {
    display: none;
  }
}
</style>
