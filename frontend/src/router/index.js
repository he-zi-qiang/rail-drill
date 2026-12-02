import { createRouter, createWebHashHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { ROLES } from '@/utils/dict'
import MainLayout from '@/layout/MainLayout.vue'

const ALL = ['STUDENT', 'INSTRUCTOR', 'TRAIN_ADMIN', 'ADMIN', 'DEPT_LEADER']

// 路由路径与规划文档 8.3 节一致；正式版由登录后返回的 sys_menu 动态生成，后端注解鉴权为最终防线。
const routes = [
  { path: '/login', name: 'login', component: () => import('@/views/login/LoginView.vue'), meta: { title: '登录', public: true } },
  {
    path: '/exam/answer/:recordId',
    name: 'exam-answer',
    component: () => import('@/views/exam/ExamAnswer.vue'),
    meta: { title: '在线考试', roles: ['STUDENT'] }
  },
  {
    path: '/',
    component: MainLayout,
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', name: 'dashboard', component: () => import('@/views/dashboard/DashboardView.vue'), meta: { title: '工作台', roles: ALL } },
      { path: 'drill/hall', name: 'drill-hall', component: () => import('@/views/drill/DrillHall.vue'), meta: { title: '演练中心', roles: ['STUDENT'] } },
      { path: 'drill/scripts', name: 'drill-scripts', component: () => import('@/views/drill/DrillScripts.vue'), meta: { title: '剧本管理', roles: ['INSTRUCTOR'] } },
      { path: 'cert/enroll', name: 'cert-enroll', component: () => import('@/views/cert/MyEnroll.vue'), meta: { title: '培训报名', roles: ['STUDENT'] } },
      { path: 'drill/run/:recordId', name: 'drill-run', component: () => import('@/views/drill/DrillRun.vue'), meta: { title: '演练对话', roles: ['STUDENT'] } },
      { path: 'drill/report/:recordId', name: 'drill-report', component: () => import('@/views/drill/DrillReport.vue'), meta: { title: '评分报告', roles: ['STUDENT', 'INSTRUCTOR', 'TRAIN_ADMIN', 'DEPT_LEADER'] } },
      { path: 'practice', name: 'practice', component: () => import('@/views/practice/PracticeView.vue'), meta: { title: '我的考试', roles: ['STUDENT'] } },
      { path: 'exam/manage', name: 'exam-manage', component: () => import('@/views/exam/ExamManage.vue'), meta: { title: '考试与阅卷', roles: ['INSTRUCTOR'] } },
      { path: 'drill/records', name: 'drill-records', component: () => import('@/views/drill/DrillRecords.vue'), meta: { title: '演练成绩', roles: ['INSTRUCTOR', 'TRAIN_ADMIN', 'DEPT_LEADER'] } },
      { path: 'kb/qa', name: 'kb-qa', component: () => import('@/views/kb/KbQa.vue'), meta: { title: '规章问答', roles: ['STUDENT', 'INSTRUCTOR'] } },
      { path: 'kb/documents', name: 'kb-documents', component: () => import('@/views/kb/KbDocuments.vue'), meta: { title: '知识库文档', roles: ['INSTRUCTOR'] } },
      { path: 'question/bank', name: 'question-bank', component: () => import('@/views/question/QuestionBank.vue'), meta: { title: '题库管理', roles: ['INSTRUCTOR'] } },
      { path: 'qgen/review', name: 'qgen-review', component: () => import('@/views/qgen/QgenReview.vue'), meta: { title: 'AI 出题审核', roles: ['INSTRUCTOR'] } },
      { path: 'cert/plans', name: 'cert-plans', component: () => import('@/views/cert/PlanEnroll.vue'), meta: { title: '培训计划与报名审批', roles: ['TRAIN_ADMIN', 'DEPT_LEADER'] } },
      { path: 'stats/exam', name: 'stats-exam', component: () => import('@/views/stats/ExamStats.vue'), meta: { title: '考试成绩统计', roles: ['INSTRUCTOR', 'TRAIN_ADMIN', 'DEPT_LEADER'] } },
      { path: 'question/papers', name: 'question-papers', component: () => import('@/views/question/PaperManage.vue'), meta: { title: '试卷管理', roles: ['INSTRUCTOR'] } },
      { path: 'system/roles', name: 'system-roles', component: () => import('@/views/system/RoleManage.vue'), meta: { title: '角色与权限', roles: ['ADMIN'] } },
      { path: 'system/depts', name: 'system-depts', component: () => import('@/views/system/DeptPost.vue'), meta: { title: '部门与岗位', roles: ['ADMIN'] } },
      { path: 'system/oper-logs', name: 'system-oper-logs', component: () => import('@/views/system/OperLog.vue'), meta: { title: '操作日志', roles: ['ADMIN'] } },
      { path: 'practice/drill-questions', name: 'QuestionPractice', component: () => import('@/views/practice/QuestionPractice.vue'), meta: { title: '题库练习', roles: ['STUDENT'] } },
      { path: 'practice/wrong-book', name: 'WrongBook', component: () => import('@/views/practice/WrongBook.vue'), meta: { title: '错题本', roles: ['STUDENT'] } },
      { path: 'stats/kb', name: 'stats-kb', component: () => import('@/views/stats/KbStats.vue'), meta: { title: '问答统计', roles: ['INSTRUCTOR', 'ADMIN'] } },
      { path: 'cert/certificates', name: 'cert-certificates', component: () => import('@/views/cert/Certificates.vue'), meta: { title: '资格证管理', roles: ['TRAIN_ADMIN', 'DEPT_LEADER', 'STUDENT'] } },
      { path: 'system/users', name: 'system-users', component: () => import('@/views/system/UserManage.vue'), meta: { title: '用户管理', roles: ['ADMIN'] } },
      { path: 'ai/logs', name: 'ai-logs', component: () => import('@/views/ai/AiLogs.vue'), meta: { title: 'AI 调用日志与故障开关', roles: ['ADMIN'] } },
      { path: '403', name: 'forbidden', component: () => import('@/views/error/ForbiddenView.vue'), meta: { title: '无权访问', roles: ALL } }
    ]
  },
  { path: '/:pathMatch(.*)*', name: 'not-found', component: () => import('@/views/error/NotFoundView.vue'), meta: { title: '页面不存在', public: true } }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

router.beforeEach(async (to) => {
  const store = useUserStore()
  // 开发演示：URL 参数 ?role=STUDENT 等以该角色的演示账号登录（便于截图与演示，生产构建不启用）
  const qRole = typeof to.query.role === 'string' ? to.query.role.toUpperCase() : ''
  if (import.meta.env.DEV && qRole && ROLES[qRole] && (!store.isLogin || store.role !== qRole)) {
    try { await store.switchRole(qRole) } catch (e) { /* 登录失败则进入登录页 */ }
  }
  if (to.meta.public) return true
  if (!store.isLogin) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.meta.roles && !to.meta.roles.includes(store.role)) {
    return { path: '/403', query: { from: to.path } }
  }
  return true
})

router.afterEach((to) => {
  document.title = (to.meta.title ? to.meta.title + ' - ' : '') + '城轨应急演练考核系统'
})

export default router
