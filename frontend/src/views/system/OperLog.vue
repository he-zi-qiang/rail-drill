<template>
  <el-card shadow="never">
    <template #header>
      <div class="hd">
        <span>操作日志</span>
        <div class="filters">
          <el-select v-model="q.module" clearable placeholder="模块" size="small" style="width: 130px" @change="search">
            <el-option v-for="m in modules" :key="m" :label="m" :value="m" />
          </el-select>
          <el-select v-model="q.userId" clearable filterable placeholder="操作人" size="small" style="width: 150px" @change="search">
            <el-option v-for="u in users" :key="u.id" :label="`${u.realName}（${u.username}）`" :value="u.id" />
          </el-select>
          <el-select v-model="q.result" clearable placeholder="结果" size="small" style="width: 90px" @change="search">
            <el-option label="成功" :value="1" /><el-option label="失败" :value="0" />
          </el-select>
          <el-button size="small" @click="load">刷新</el-button>
        </div>
      </div>
    </template>
    <el-table :data="list" size="small" border v-loading="loading">
      <el-table-column prop="createTime" label="时间" width="150" />
      <el-table-column label="操作人" width="130"><template #default="{ row }">{{ row.realName ? `${row.realName}（${row.username}）` : '—' }}</template></el-table-column>
      <el-table-column prop="module" label="模块" width="100" />
      <el-table-column prop="action" label="操作" min-width="260" show-overflow-tooltip />
      <el-table-column label="参数摘要" min-width="160" show-overflow-tooltip><template #default="{ row }">{{ row.paramsDigest || '—' }}</template></el-table-column>
      <el-table-column label="结果" width="70"><template #default="{ row }"><el-tag size="small" :type="row.result === 1 ? 'success' : 'danger'">{{ row.result === 1 ? '成功' : '失败' }}</el-tag></template></el-table-column>
      <el-table-column label="耗时" width="80"><template #default="{ row }">{{ row.costMs ?? '—' }} ms</template></el-table-column>
    </el-table>
    <div class="pager">
      <span class="muted">记录 POST / PUT / DELETE 请求（含登录），密码类参数不入库。</span>
      <el-pagination v-model:current-page="q.page" v-model:page-size="q.size" :total="total" :page-sizes="[20, 50, 100]"
        layout="total, sizes, prev, pager, next" size="small" background @current-change="load" @size-change="search" />
    </div>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { getOperLogs, getOperLogModules, getUsers } from '@/api/system'

const list = ref([]); const total = ref(0); const loading = ref(false)
const modules = ref([]); const users = ref([])
const q = reactive({ module: '', userId: null, result: null, page: 1, size: 20 })

async function load() {
  loading.value = true
  try {
    const params = { page: q.page, size: q.size }
    if (q.module) params.module = q.module
    if (q.userId) params.userId = q.userId
    if (q.result === 0 || q.result === 1) params.result = q.result
    const d = await getOperLogs(params)
    list.value = d.list; total.value = d.total
  } finally { loading.value = false }
}
function search() { q.page = 1; load() }

onMounted(async () => {
  await load()
  const [m, u] = await Promise.all([getOperLogModules(), getUsers()])
  modules.value = m; users.value = u
})
</script>

<style scoped>
.hd { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px; }
.filters { display: flex; gap: 8px; flex-wrap: wrap; }
.pager { display: flex; justify-content: space-between; align-items: center; margin-top: 12px; flex-wrap: wrap; gap: 8px; }
.muted { color: #909399; font-size: 12px; }
</style>
