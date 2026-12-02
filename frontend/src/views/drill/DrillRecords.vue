<template>
  <el-card shadow="never">
    <template #header>
      <div class="hd"><span>演练成绩</span>
        <el-radio-group v-model="status" size="small" @change="load">
          <el-radio-button value="">全部</el-radio-button><el-radio-button value="SCORED">待确认</el-radio-button><el-radio-button value="CONFIRMED">已确认</el-radio-button>
        </el-radio-group>
      </div>
    </template>
    <el-table :data="rows" size="small" border>
      <el-table-column prop="id" label="记录号" width="70" />
      <el-table-column prop="student" label="学员" width="80" />
      <el-table-column prop="dept" label="车站" width="100" />
      <el-table-column prop="scriptName" label="剧本" min-width="140" />
      <el-table-column label="用途" width="90"><template #default="{ row }"><el-tag size="small" :type="row.purpose === 'ASSESS' ? 'danger' : 'success'">{{ row.purpose === 'ASSESS' ? `考核 #${row.attemptNo}` : '练习' }}</el-tag></template></el-table-column>
      <el-table-column label="模式" width="120"><template #default="{ row }">{{ row.mode === 'AI' ? 'AI 对话' : '剧情树' }} <el-tag v-if="row.degraded" size="small" type="warning">降级</el-tag></template></el-table-column>
      <el-table-column label="状态" width="90"><template #default="{ row }">{{ { SCORED: row.purpose === 'ASSESS' ? '待确认' : '已评分', CONFIRMED: '已确认', ABORTED: '已中止', SCORING: '评分中' }[row.status] }}</template></el-table-column>
      <el-table-column label="AI 沟通分" width="90"><template #default="{ row }">{{ { PENDING: '待补', DONE: '已评', MANUAL: '教员给分' }[row.aiScoreStatus] || '—' }}</template></el-table-column>
      <el-table-column prop="finalScore" label="总分" width="70" />
      <el-table-column prop="startAt" label="开始时间" width="160" />
      <el-table-column label="操作" width="90"><template #default="{ row }"><el-button v-if="row.status !== 'ABORTED'" link type="primary" @click="router.push('/drill/report/' + row.id)">评分报告</el-button><span v-else>—</span></template></el-table-column>
    </el-table>
  </el-card>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import http from '@/api/http'

const router = useRouter()
const rows = ref([])
const status = ref('')
const load = async () => { rows.value = await http.get('/drill/records/all', { params: { status: status.value } }) }
onMounted(load)
</script>

<style scoped>.hd { display: flex; justify-content: space-between; align-items: center; }</style>
