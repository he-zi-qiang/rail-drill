<template>
  <div class="page">
    <el-card shadow="never">
      <template #header>可报名的培训计划</template>
      <el-empty v-if="!open.length" description="当前没有处于报名期的培训计划" />
      <el-table v-else :data="open" size="small" border>
        <el-table-column prop="name" label="培训计划" min-width="220" />
        <el-table-column label="岗位" width="100"><template #default="{ row }">{{ POSTS[row.postId] }}</template></el-table-column>
        <el-table-column label="报名时间" width="200"><template #default="{ row }">{{ row.enrollStart }} 至 {{ row.enrollEnd }}</template></el-table-column>
        <el-table-column label="考核剧本" min-width="160"><template #default="{ row }">{{ row.assessScript || '—' }}</template></el-table-column>
        <el-table-column label="操作" width="110">
          <template #default="{ row }">
            <el-tag v-if="mineOf(row.id)" size="small" :type="ES[mineOf(row.id).status].type">{{ ES[mineOf(row.id).status].label }}</el-tag>
            <el-button v-else link type="primary" @click="enroll(row)">报名</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
    <el-card shadow="never">
      <template #header>我的报名</template>
      <el-table :data="mine" size="small" border>
        <el-table-column prop="planName" label="培训计划" min-width="220" />
        <el-table-column prop="applyTime" label="申请时间" width="150" />
        <el-table-column label="状态" width="90"><template #default="{ row }"><el-tag size="small" :type="ES[row.status].type">{{ ES[row.status].label }}</el-tag></template></el-table-column>
        <el-table-column label="审批人 / 驳回原因" min-width="180"><template #default="{ row }">{{ row.approver || '—' }}{{ row.remark ? '；' + row.remark : '' }}</template></el-table-column>
        <el-table-column label="操作" width="90">
          <template #default="{ row }"><el-button v-if="['PENDING', 'APPROVED'].includes(row.status)" link type="danger" @click="cancel(row)">取消报名</el-button></template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'
import { POSTS } from '@/utils/dict'

const ES = { PENDING: { label: '待审批', type: 'warning' }, APPROVED: { label: '已通过', type: 'success' }, REJECTED: { label: '已驳回', type: 'danger' }, CANCELLED: { label: '已取消', type: 'info' } }
const plans = ref([])
const mine = ref([])
const open = computed(() => plans.value.filter((p) => p.status === 'ENROLLING'))
const mineOf = (planId) => mine.value.find((e) => e.planId === planId && !['CANCELLED', 'REJECTED'].includes(e.status))
const load = async () => { plans.value = await http.get('/training-plans'); mine.value = await http.get('/enrolls/mine') }
onMounted(load)
async function enroll(row) {
  await ElMessageBox.confirm(`报名“${row.name}”？提交后由培训管理员审批。`, '报名培训')
  await http.post('/enrolls', { planId: Number(row.id) })
  ElMessage.success('已提交报名，等待审批')
  await load()
}
async function cancel(row) {
  await ElMessageBox.confirm('确定取消该报名？', '取消报名', { type: 'warning' })
  await http.put(`/enrolls/${row.id}/cancel`)
  await load()
}
</script>

<style scoped>.page { display: flex; flex-direction: column; gap: 12px; }</style>
