<template>
  <div class="page">
    <el-card shadow="never">
      <div class="bar">
        <el-select v-model="f.kpId" placeholder="知识点" clearable size="small" @change="load"><el-option v-for="k in kps" :key="k.id" :label="k.name" :value="k.id" /></el-select>
        <el-select v-model="f.qType" placeholder="题型" clearable size="small" @change="load"><el-option v-for="(v, k) in Q" :key="k" :label="v" :value="k" /></el-select>
        <el-select v-model="f.source" placeholder="来源" clearable size="small" @change="load"><el-option v-for="(v, k) in SRC" :key="k" :label="v" :value="k" /></el-select>
        <el-select v-model="f.reviewStatus" placeholder="审核状态" clearable size="small" @change="load"><el-option v-for="(v, k) in RS" :key="k" :label="v.label" :value="k" /></el-select>
        <span class="grow" />
        <el-button size="small" @click="randOpen = true">随机组卷</el-button>
        <el-button type="primary" size="small" @click="openNew">新增题目</el-button>
      </div>
      <el-table :data="list" size="small" border>
        <el-table-column prop="id" label="ID" width="55" />
        <el-table-column label="题型" width="70"><template #default="{ row }">{{ Q[row.qType] }}</template></el-table-column>
        <el-table-column prop="stem" label="题干" min-width="280" show-overflow-tooltip />
        <el-table-column label="答案" width="80"><template #default="{ row }">{{ row.qType === 'SHORT' ? '要点' : row.answer === 'T' ? '对' : row.answer === 'F' ? '错' : row.answer }}</template></el-table-column>
        <el-table-column label="难度" width="60"><template #default="{ row }">{{ row.difficulty }}</template></el-table-column>
        <el-table-column label="知识点" width="130"><template #default="{ row }">{{ kps.find((k) => k.id === row.kpId)?.name }}</template></el-table-column>
        <el-table-column label="来源" width="80"><template #default="{ row }"><el-tag size="small" :type="row.source === 'AI' ? 'warning' : 'primary'">{{ SRC[row.source] }}</el-tag></template></el-table-column>
        <el-table-column label="审核" width="80"><template #default="{ row }"><el-tag size="small" :type="RS[row.reviewStatus].type">{{ RS[row.reviewStatus].label }}</el-tag></template></el-table-column>
        <el-table-column label="操作" width="70"><template #default="{ row }"><el-button link type="danger" @click="del(row)">删除</el-button></template></el-table-column>
      </el-table>
    </el-card>
    <el-card shadow="never">
      <template #header>试卷</template>
      <el-table :data="papers" size="small" border>
        <el-table-column prop="id" label="ID" width="55" />
        <el-table-column prop="title" label="试卷" min-width="200" />
        <el-table-column label="组卷方式" width="90"><template #default="{ row }">{{ row.composeMode === 'RANDOM' ? '随机' : '手动' }}</template></el-table-column>
        <el-table-column prop="questionCount" label="题数" width="60" />
        <el-table-column prop="totalScore" label="总分" width="70" />
        <el-table-column prop="passScore" label="及格线" width="70" />
        <el-table-column prop="durationMin" label="时长(分)" width="80" />
        <el-table-column label="状态" width="90"><template #default="{ row }"><el-tag size="small" :type="row.status === 'LOCKED' ? 'info' : 'success'">{{ row.status === 'LOCKED' ? '已锁定' : '草稿' }}</el-tag></template></el-table-column>
      </el-table>
    </el-card>
    <el-dialog v-model="edit" title="新增题目" width="560px">
      <el-form :model="q" label-width="70px">
        <el-form-item label="题型"><el-radio-group v-model="q.qType"><el-radio-button v-for="(v, k) in Q" :key="k" :value="k">{{ v }}</el-radio-button></el-radio-group></el-form-item>
        <el-form-item label="知识点"><el-select v-model="q.kpId"><el-option v-for="k in kps" :key="k.id" :label="k.name" :value="k.id" /></el-select></el-form-item>
        <el-form-item label="题干"><el-input v-model="q.stem" type="textarea" /></el-form-item>
        <template v-if="q.qType === 'SINGLE' || q.qType === 'MULTI'">
          <el-form-item v-for="o in opts" :key="o.key" :label="'选项 ' + o.key"><el-input v-model="o.text" /></el-form-item>
          <el-form-item label="答案"><el-input v-model="q.answer" placeholder="单选如 A，多选如 A,C" /></el-form-item>
        </template>
        <el-form-item v-if="q.qType === 'JUDGE'" label="答案"><el-radio-group v-model="q.answer"><el-radio value="T">对</el-radio><el-radio value="F">错</el-radio></el-radio-group></el-form-item>
        <el-form-item v-if="q.qType === 'SHORT'" label="得分要点"><el-input v-model="q.scorePoints" type="textarea" :rows="4" placeholder='[{"point":"要点","score":5,"keywords":["关键词"]}]' /></el-form-item>
        <el-form-item label="难度"><el-rate v-model="q.difficulty" :max="3" /></el-form-item>
        <el-form-item label="解析"><el-input v-model="q.analysis" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="edit = false">取消</el-button><el-button type="primary" @click="save">保存</el-button></template>
    </el-dialog>
    <el-dialog v-model="randOpen" title="随机组卷" width="560px">
      <el-form label-width="70px">
        <el-form-item label="标题"><el-input v-model="rp.title" /></el-form-item>
        <el-form-item v-for="(r, i) in rp.rules" :key="i" :label="Q[r.qType]">
          数量 <el-input-number v-model="r.count" :min="0" size="small" /> 每题 <el-input-number v-model="r.score" :min="1" size="small" /> 分
        </el-form-item>
        <el-form-item label="及格线"><el-input-number v-model="rp.passScore" /></el-form-item>
        <el-form-item label="时长"><el-input-number v-model="rp.durationMin" :min="10" /> 分钟</el-form-item>
      </el-form>
      <template #footer><el-button @click="randOpen = false">取消</el-button><el-button type="primary" @click="random">生成试卷</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'

const Q = { SINGLE: '单选', MULTI: '多选', JUDGE: '判断', SHORT: '简答' }
const SRC = { MANUAL: '人工', IMPORT: '导入', AI: 'AI 生成' }
const RS = { PENDING: { label: '待审核', type: 'warning' }, APPROVED: { label: '已通过', type: 'success' }, REJECTED: { label: '已驳回', type: 'danger' } }
const kps = ref([]); const list = ref([]); const papers = ref([]); const f = reactive({ kpId: null, qType: '', source: '', reviewStatus: '' })
const edit = ref(false); const randOpen = ref(false)
const q = reactive({ qType: 'SINGLE', kpId: 3, stem: '', answer: '', analysis: '', scorePoints: '', difficulty: 1 })
const opts = ref([])
const rp = reactive({ title: '随机组卷试卷', passScore: 60, durationMin: 60, rules: [{ qType: 'SINGLE', count: 3, score: 10 }, { qType: 'MULTI', count: 2, score: 15 }, { qType: 'JUDGE', count: 4, score: 10 }] })
const load = async () => { list.value = await http.get('/questions', { params: f }) }
onMounted(async () => { kps.value = (await http.get('/knowledge-points')).filter((k) => k.parentId !== 0); await load(); papers.value = await http.get('/papers') })
function openNew() { opts.value = ['A', 'B', 'C', 'D'].map((key) => ({ key, text: '' })); Object.assign(q, { stem: '', answer: '', analysis: '', scorePoints: '' }); edit.value = true }
async function save() {
  const body = { ...q, options: ['SINGLE', 'MULTI'].includes(q.qType) ? JSON.stringify(opts.value) : null }
  await http.post('/questions', body); ElMessage.success('已保存'); edit.value = false; await load()
}
async function del(row) { await ElMessageBox.confirm('删除后不能用于组卷，确定删除？', '删除题目', { type: 'warning' }); await http.delete(`/questions/${row.id}`); await load() }
async function random() {
  const r = await http.post('/papers/random', { ...rp, rules: rp.rules.filter((x) => x.count > 0) })
  ElMessage.success(`已生成试卷：${r.questionCount} 题，共 ${r.totalScore} 分`); randOpen.value = false; papers.value = await http.get('/papers')
}
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 12px; }
.bar { display: flex; gap: 8px; margin-bottom: 10px; align-items: center; }
.bar .el-select { width: 130px; }
.grow { flex: 1; }
</style>
