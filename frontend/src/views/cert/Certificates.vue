<template>
  <el-card shadow="never">
    <template #header>
      <div class="hd">
        <span>岗位资格证</span>
        <div class="tools">
        <el-button v-if="isAdmin" size="small" @click="scan">到期扫描</el-button>
        <el-radio-group v-model="filter" size="small">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button v-for="(v, k) in CS" :key="k" :value="k">{{ v.label }}</el-radio-button>
        </el-radio-group>
        </div>
      </div>
    </template>
    <el-alert v-if="expiring" type="warning" :closable="false" show-icon :title="`有 ${expiring} 张证书将在 30 天内到期，已向学员和部门主管发送复训提醒。`" class="mb" />
    <el-table :data="rows" size="small" border>
      <el-table-column prop="certNo" label="证书编号" width="170" />
      <el-table-column prop="name" label="持证人" width="80" />
      <el-table-column prop="dept" label="车站" width="100" />
      <el-table-column label="岗位" width="100"><template #default="{ row }">{{ POSTS[row.postId] }}</template></el-table-column>
      <el-table-column prop="planName" label="培训计划" min-width="200" />
      <el-table-column label="理论 / 演练" width="100"><template #default="{ row }">{{ row.examScore ?? "—" }} / {{ row.drillScore ?? "—" }}</template></el-table-column>
      <el-table-column label="有效期" width="190"><template #default="{ row }">{{ row.issueDate }} 至 {{ row.expireDate }}</template></el-table-column>
      <el-table-column label="状态" width="100"><template #default="{ row }"><el-tag size="small" :type="CS[row.status].type">{{ CS[row.status].label }}</el-tag></template></el-table-column>
      <el-table-column label="备注" min-width="160"><template #default="{ row }">{{ row.revokeReason || '—' }}</template></el-table-column>
      <el-table-column v-if="isAdmin" label="操作" width="70">
        <template #default="{ row }"><el-button v-if="['VALID', 'EXPIRING'].includes(row.status)" link type="danger" @click="revoke(row)">吊销</el-button></template>
      </el-table-column>
    </el-table>
  </el-card>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getCertificates, revokeCert, scanExpiring } from '@/api/cert'
import { useUserStore } from '@/stores/user'
import { POSTS } from '@/utils/dict'

const CS = { VALID: { label: '有效', type: 'success' }, EXPIRING: { label: '即将到期', type: 'warning' }, EXPIRED: { label: '已过期', type: 'info' }, REVOKED: { label: '已吊销', type: 'danger' } }
const all = ref([])
const filter = ref('')
const rows = computed(() => (filter.value ? all.value.filter((c) => c.status === filter.value) : all.value))
const expiring = computed(() => all.value.filter((c) => c.status === 'EXPIRING').length)
const store = useUserStore()
const isAdmin = computed(() => store.role === 'TRAIN_ADMIN')
const load = async () => { all.value = await getCertificates() }
onMounted(load)
async function revoke(row) {
  const r = await ElMessageBox.prompt(`吊销 ${row.name} 的证书 ${row.certNo}，请填写原因（将通知持证人）`, '吊销证书', { type: 'warning', inputValidator: (v) => !!v?.trim() || '吊销原因不能为空' })
  await revokeCert(row.id, { reason: r.value.trim() })
  ElMessage.success('已吊销')
  await load()
}
async function scan() {
  const r = await scanExpiring()
  ElMessage.success(`扫描完成：即将到期 ${r.expiring ?? 0} 张，已过期 ${r.expired ?? 0} 张`)
  await load()
}
</script>

<style scoped>
.hd { display: flex; justify-content: space-between; align-items: center; }
.mb { margin-bottom: 12px; }
.tools { display: flex; gap: 8px; align-items: center; }
</style>
