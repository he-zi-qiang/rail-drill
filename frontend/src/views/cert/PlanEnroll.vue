<template>
  <div class="page">
    <el-card shadow="never">
      <template #header>
        <div class="hd"><span>培训计划</span><el-button type="primary" size="small" :disabled="!isAdmin" @click="openCreate">新建计划</el-button></div>
      </template>
      <el-table :data="plans" size="small" border>
        <el-table-column prop="name" label="计划名称" min-width="200" />
        <el-table-column label="岗位" width="90"><template #default="{ row }">{{ POSTS[row.postId] }}</template></el-table-column>
        <el-table-column label="报名时间" width="190"><template #default="{ row }">{{ row.enrollStart }} 至 {{ row.enrollEnd }}</template></el-table-column>
        <el-table-column label="考核剧本 / 练习剧本" min-width="200"><template #default="{ row }">{{ row.assessScript || '未绑定' }} / {{ row.practiceScript || '未绑定' }}</template></el-table-column>
        <el-table-column label="报名" width="110"><template #default="{ row }">通过 {{ row.approved }}，待审 {{ row.pending }}</template></el-table-column>
        <el-table-column label="状态" width="90"><template #default="{ row }"><el-tag size="small" :type="PS[row.status].type">{{ PS[row.status].label }}</el-tag></template></el-table-column>
        <el-table-column label="操作" width="170">
          <template #default="{ row }">
            <el-button v-if="isAdmin && NEXT[row.status]" link type="warning" @click="advance(row)">{{ NEXT[row.status] }}</el-button>
            <el-button link type="primary" :disabled="!isAdmin || !['IN_PROGRESS', 'FINISHED'].includes(row.status)" @click="openEvaluate(row)">资格评定</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card shadow="never">
      <template #header>报名审批</template>
      <el-table :data="enrolls" size="small" border>
        <el-table-column prop="name" label="学员" width="80" />
        <el-table-column prop="dept" label="车站" width="100" />
        <el-table-column prop="planName" label="培训计划" min-width="200" />
        <el-table-column prop="applyTime" label="申请时间" width="140" />
        <el-table-column label="状态" width="90"><template #default="{ row }"><el-tag size="small" :type="ES[row.status].type">{{ ES[row.status].label }}</el-tag></template></el-table-column>
        <el-table-column label="审批人 / 备注" min-width="160"><template #default="{ row }">{{ row.approver || '—' }}{{ row.remark ? '；' + row.remark : '' }}</template></el-table-column>
        <el-table-column label="操作" width="130">
          <template #default="{ row }">
            <template v-if="row.status === 'PENDING' && isAdmin">
              <el-button link type="success" @click="audit(row, 'APPROVED')">通过</el-button>
              <el-button link type="danger" @click="audit(row, 'REJECTED')">驳回</el-button>
            </template>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="muted tip">部门主管只能查看本部门报名，不能审批。</div>
    </el-card>

    <el-dialog v-model="evalOpen" :title="`资格评定 · ${current?.name || ''}`" width="640px">
      <el-alert type="info" :closable="false" show-icon title="理论考试及格，且考核演练成绩已经教员确认、不低于岗位及格线（80 分），才发放资格证；有效期 24 个月。" />
      <el-table :data="evalRows" size="small" border class="mt" v-loading="evaluating">
        <el-table-column prop="name" label="学员" width="90" />
        <el-table-column label="结果" width="90"><template #default="{ row }"><el-tag size="small" :type="row.issued ? 'success' : 'danger'">{{ row.issued ? '发证' : '不发证' }}</el-tag></template></el-table-column>
        <el-table-column label="证书编号 / 原因" min-width="260"><template #default="{ row }">{{ row.issued ? `${row.certNo}（有效期至 ${row.expireDate}）` : row.reason }}</template></el-table-column>
      </el-table>
      <template #footer><el-button @click="evalOpen = false">关闭</el-button><el-button type="primary" :loading="evaluating" @click="runEvaluate">开始评定</el-button></template>
    </el-dialog>
    <el-dialog v-model="createOpen" title="新建培训计划" width="560px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="计划名称"><el-input v-model="form.title" maxlength="100" /></el-form-item>
        <el-form-item label="岗位"><el-select v-model="form.postId"><el-option v-for="(v, k) in POSTS" :key="k" :label="v" :value="Number(k)" /></el-select></el-form-item>
        <el-form-item label="报名开始"><el-date-picker v-model="form.enrollStart" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
        <el-form-item label="报名截止"><el-date-picker v-model="form.enrollEnd" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
        <el-form-item label="考核剧本"><el-select v-model="form.assessScriptId" placeholder="仅可选已发布剧本"><el-option v-for="s in published" :key="s.id" :label="`${s.title} v${s.version}`" :value="s.id" /></el-select></el-form-item>
        <el-form-item label="练习剧本"><el-select v-model="form.practiceScriptId" clearable placeholder="可选"><el-option v-for="s in published" :key="s.id" :label="`${s.title} v${s.version}`" :value="s.id" /></el-select></el-form-item>
      </el-form>
      <div class="muted">报名开始时间晚于当前时间时计划为草稿，否则直接进入报名中。</div>
      <template #footer><el-button @click="createOpen = false">取消</el-button><el-button type="primary" @click="createPlan">创建</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import http from '@/api/http'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getPlans, getEnrolls, auditEnroll, evaluate } from '@/api/cert'
import { useUserStore } from '@/stores/user'
import { POSTS } from '@/utils/dict'

const PS = { DRAFT: { label: '草稿', type: 'info' }, ENROLLING: { label: '报名中', type: 'primary' }, IN_PROGRESS: { label: '培训中', type: 'success' }, FINISHED: { label: '已结束', type: 'info' } }
const ES = { PENDING: { label: '待审批', type: 'warning' }, APPROVED: { label: '已通过', type: 'success' }, REJECTED: { label: '已驳回', type: 'danger' }, CANCELLED: { label: '已取消', type: 'info' } }

const store = useUserStore()
const isAdmin = computed(() => store.role === 'TRAIN_ADMIN')
const plans = ref([])
const enrolls = ref([])
const evalOpen = ref(false)
const current = ref(null)
const evalRows = ref([])
const evaluating = ref(false)

onMounted(async () => {
  plans.value = await getPlans()
  enrolls.value = await getEnrolls()
})

// 新建计划与状态推进：草稿 → 报名中 → 培训中 → 已结束
const NEXT = { DRAFT: '开放报名', ENROLLING: '开始培训', IN_PROGRESS: '结束计划' }
const createOpen = ref(false)
const published = ref([])
const form = reactive({ title: '', postId: 1, enrollStart: '', enrollEnd: '', assessScriptId: null, practiceScriptId: null })
async function openCreate() {
  published.value = (await http.get('/drill/scripts/admin')).filter((s) => s.status === 'PUBLISHED')
  createOpen.value = true
}
async function createPlan() {
  if (!form.title.trim() || !form.enrollStart || !form.enrollEnd || !form.assessScriptId) return ElMessage.warning('请填写名称、报名时间并选择考核剧本')
  const r = await http.post('/training-plans', { ...form, title: form.title.trim() })
  ElMessage.success(`已创建（${PS[r.status].label}）`)
  createOpen.value = false
  plans.value = await getPlans()
}
async function advance(row) {
  await ElMessageBox.confirm(`将“${row.name}”${NEXT[row.status]}？`, '推进计划状态')
  const r = await http.put(`/training-plans/${row.id}/advance`)
  row.status = r.status
  ElMessage.success('已推进')
}

async function audit(row, status) {
  let rejectReason
  if (status === 'REJECTED') {
    const r = await ElMessageBox.prompt('请填写驳回原因（将通知学员）', '驳回报名', { inputValidator: (v) => !!v?.trim() || '驳回原因不能为空' })
    rejectReason = r.value.trim()
  }
  await auditEnroll(row.id, { status, rejectReason })
  row.remark = rejectReason
  row.status = status
  row.approver = store.user?.realName || '培训管理员'
  ElMessage.success(status === 'APPROVED' ? '已通过' : '已驳回')
  plans.value = await getPlans()
}

function openEvaluate(row) {
  current.value = row
  evalRows.value = []
  evalOpen.value = true
}

// 对本计划全部已通过报名的学员评定；失败原因由 http 拦截器提示
async function runEvaluate() {
  evaluating.value = true
  try {
    const ids = enrolls.value.filter((e) => e.planId === current.value.id && e.status === 'APPROVED').map((e) => Number(e.userId))
    evalRows.value = await evaluate({ planId: Number(current.value.id), userIds: ids })
  } finally {
    evaluating.value = false
  }
}
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 12px; }
.hd { display: flex; justify-content: space-between; align-items: center; }
.muted { color: #909399; font-size: 12px; }
.tip { margin-top: 8px; }
.mt { margin-top: 12px; }
</style>
