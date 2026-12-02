<template>
  <el-card shadow="never">
    <template #header>我的考试</template>
    <el-table :data="exams" size="small" border>
      <el-table-column prop="title" label="考试" min-width="220" />
      <el-table-column label="时间" min-width="260"><template #default="{ row }">{{ row.startTime }} 至 {{ row.endTime }}</template></el-table-column>
      <el-table-column prop="durationMin" label="时长(分)" width="80" />
      <el-table-column prop="passScore" label="及格线" width="70" />
      <el-table-column label="状态" width="100"><template #default="{ row }"><el-tag size="small" :type="ST[row.recordStatus].type">{{ ST[row.recordStatus].label }}</el-tag></template></el-table-column>
      <el-table-column label="成绩" width="80"><template #default="{ row }"><b v-if="row.score !== null">{{ row.score }}</b><span v-else class="muted">—</span></template></el-table-column>
      <el-table-column label="操作" width="110">
        <template #default="{ row }">
          <el-button v-if="['NOT_STARTED', 'ANSWERING'].includes(row.recordStatus)" link type="primary" @click="start(row)">{{ row.recordStatus === 'ANSWERING' ? '继续作答' : '开始考试' }}</el-button>
          <el-button v-else-if="row.score !== null" link @click="router.push('/exam/answer/' + row.recordId)">查看</el-button>
        </template>
      </el-table-column>
    </el-table>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import http from '@/api/http'

const ST = { NOT_STARTED: { label: '未开始', type: 'info' }, ANSWERING: { label: '作答中', type: 'primary' }, SUBMITTED: { label: '已交卷', type: 'warning' }, REVIEWING: { label: '阅卷中', type: 'warning' }, GRADED: { label: '已评分', type: 'success' } }
const router = useRouter()
const exams = ref([])
onMounted(async () => { exams.value = await http.get('/exams') })
async function start(row) {
  if (row.recordStatus === 'NOT_STARTED') await ElMessageBox.confirm(`考试时长 ${row.durationMin} 分钟，切屏超过 ${row.maxSwitch} 次将强制交卷。开始后计时不可暂停。`, '开始考试', { type: 'warning' })
  const v = await http.post(`/exams/${row.id}/start`)
  router.push('/exam/answer/' + v.recordId)
}
</script>

<style scoped>.muted { color: #909399; }</style>
