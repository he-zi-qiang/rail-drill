<template>
  <div class="page">
    <el-card shadow="never">
      <template #header>
        <div class="hd"><span>AI 出题</span><span class="muted">采纳率 {{ stats.adoptionRate ?? 0 }}%（直接通过 {{ stats.approvedDirect ?? stats.approved ?? 0 }}、修改后通过 {{ stats.approvedEdited ?? 0 }}、驳回 {{ stats.rejected ?? 0 }}、待审核 {{ stats.pending ?? 0 }}）· 直接采纳率 {{ stats.directRate ?? 0 }}%</span></div>
      </template>
      <el-form inline size="small">
        <el-form-item label="知识点"><el-select v-model="t.kpId" style="width: 160px"><el-option v-for="k in kps" :key="k.id" :label="k.name" :value="k.id" /></el-select></el-form-item>
        <el-form-item label="题型"><el-select v-model="t.qType" style="width: 90px"><el-option label="单选" value="SINGLE" /><el-option label="多选" value="MULTI" /><el-option label="判断" value="JUDGE" /></el-select></el-form-item>
        <el-form-item label="数量"><el-input-number v-model="t.count" :min="1" :max="10" /></el-form-item>
        <el-form-item label="难度"><el-rate v-model="t.difficulty" :max="3" /></el-form-item>
        <el-form-item><el-button type="primary" @click="create">生成</el-button></el-form-item>
      </el-form>
      <el-table :data="tasks" size="small" border>
        <el-table-column prop="id" label="任务" width="60" />
        <el-table-column label="知识点" width="140"><template #default="{ row }">{{ kps.find((k) => k.id === row.kpId)?.name }}</template></el-table-column>
        <el-table-column prop="count" label="数量" width="60" />
        <el-table-column label="进度" width="160"><template #default="{ row }"><el-progress :percentage="row.progress" :status="row.status === 'FAILED' ? 'exception' : row.status === 'DONE' ? 'success' : ''" /></template></el-table-column>
        <el-table-column label="生成 / 通过校验" width="120"><template #default="{ row }">{{ row.generatedCount }} / {{ row.passedCount }}</template></el-table-column>
        <el-table-column prop="status" label="状态" width="80" />
        <el-table-column prop="errorMsg" label="说明" min-width="200" />
      </el-table>
    </el-card>
    <el-card shadow="never">
      <template #header>待审核题目（{{ pending.length }}）</template>
      <el-empty v-if="!pending.length" description="没有待审核的题目" />
      <div v-for="p in pending" :key="p.id" class="item">
        <div class="stem"><el-tag size="small" type="warning">AI 生成</el-tag> <el-tag size="small" type="info">{{ TYPE_LABEL[typeOf(p)] }}</el-tag> {{ p.stem }}</div>
        <div v-for="o in parse(p.options)" :key="o.key" :class="['opt', p.answer.split(',').includes(o.key) && 'right']">{{ o.key }}. {{ o.text }}</div>
        <div v-if="typeOf(p) === 'JUDGE'" class="opt right">答案：{{ p.answer === 'T' ? '对' : '错' }}</div>
        <div v-if="p.analysis" class="ana"><b>解析：</b>{{ p.analysis }}</div>
        <div class="src"><b>出处原文：</b>{{ p.sourceQuote }}</div>
        <div class="ops">
          <el-button size="small" type="success" @click="review(p, 'APPROVE')">通过</el-button>
          <el-button size="small" type="primary" plain @click="openEdit(p)">修改后通过</el-button>
          <el-select v-model="p._reason" size="small" placeholder="驳回原因" style="width: 120px"><el-option v-for="r in REASONS" :key="r" :label="r" :value="r" /></el-select>
          <el-button size="small" type="danger" :disabled="!p._reason" @click="review(p, 'REJECT')">驳回</el-button>
        </div>
      </div>
    </el-card>

    <el-dialog v-model="editOpen" title="修改后通过" width="620px" :close-on-click-modal="false">
      <el-form :model="e" label-width="70px" size="small">
        <el-form-item label="题型"><el-tag size="small">{{ TYPE_LABEL[e.qType] }}</el-tag><span class="muted" style="margin-left: 8px">题型不可修改；修改后按人工录题规则重新校验</span></el-form-item>
        <el-form-item label="题干"><el-input v-model="e.stem" type="textarea" :rows="3" maxlength="2000" show-word-limit /></el-form-item>
        <template v-if="e.qType !== 'JUDGE'">
          <el-form-item label="选项">
            <div class="opts">
              <div v-for="(o, i) in e.options" :key="i" class="opt-row">
                <span class="key">{{ o.key }}</span>
                <el-input v-model="o.text" placeholder="选项内容" />
                <el-button link type="danger" :disabled="e.options.length <= 3" @click="removeOpt(i)">删除</el-button>
              </div>
              <el-button link type="primary" :disabled="e.options.length >= 6" @click="addOpt">+ 添加选项</el-button>
            </div>
          </el-form-item>
          <el-form-item label="答案">
            <el-radio-group v-if="e.qType === 'SINGLE'" v-model="e.single"><el-radio v-for="o in e.options" :key="o.key" :value="o.key">{{ o.key }}</el-radio></el-radio-group>
            <el-checkbox-group v-else v-model="e.multi"><el-checkbox v-for="o in e.options" :key="o.key" :value="o.key">{{ o.key }}</el-checkbox></el-checkbox-group>
          </el-form-item>
        </template>
        <el-form-item v-else label="答案"><el-radio-group v-model="e.single"><el-radio value="T">对</el-radio><el-radio value="F">错</el-radio></el-radio-group></el-form-item>
        <el-form-item label="解析"><el-input v-model="e.analysis" type="textarea" :rows="2" maxlength="2000" /></el-form-item>
        <el-form-item label="难度"><el-rate v-model="e.difficulty" :max="3" /><span class="muted" style="margin-left: 8px">1 识记、2 理解、3 应用</span></el-form-item>
        <el-form-item label="知识点"><el-select v-model="e.kpId" style="width: 200px"><el-option v-for="k in kps" :key="k.id" :label="k.name" :value="k.id" /></el-select></el-form-item>
        <el-form-item label="出处"><div class="src" style="margin: 0">{{ e.sourceQuote }}</div></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEdit">保存并通过</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'

const REASONS = ['超纲', '答案错误', '表述不清', '重复']
const TYPE_LABEL = { SINGLE: '单选', MULTI: '多选', JUDGE: '判断', SHORT: '简答' }
// 后端 Question.qType 经 Jackson 序列化为 qtype，两种写法都兼容
const typeOf = (p) => p.qType || p.qtype
const kps = ref([]); const tasks = ref([]); const pending = ref([]); const stats = ref({})
const t = reactive({ kpId: 3, qType: 'SINGLE', count: 5, difficulty: 1 })
const parse = (s) => { try { return JSON.parse(s) || [] } catch (e) { return [] } }
const load = async () => {
  tasks.value = await http.get('/ai/question-tasks')
  pending.value = await http.get('/questions', { params: { source: 'AI', reviewStatus: 'PENDING' } })
  stats.value = await http.get('/ai/question-tasks/stats')
}
let timer
onMounted(async () => { kps.value = (await http.get('/knowledge-points')).filter((k) => k.parentId !== 0); await load(); timer = setInterval(() => tasks.value.some((x) => ['PENDING', 'RUNNING'].includes(x.status)) && load(), 2000) })
onBeforeUnmount(() => clearInterval(timer))
async function create() { await http.post('/ai/question-tasks', t); ElMessage.success('出题任务已提交'); await load() }

// 修改后通过
const editOpen = ref(false); const saving = ref(false)
const e = reactive({ id: null, qType: 'SINGLE', stem: '', options: [], single: '', multi: [], analysis: '', difficulty: 1, kpId: null, sourceQuote: '' })
const KEYS = 'ABCDEF'
function openEdit(p) {
  const type = typeOf(p)
  const ans = (p.answer || '').split(',').filter(Boolean)
  Object.assign(e, {
    id: p.id, qType: type, stem: p.stem, options: parse(p.options).map((o) => ({ key: o.key, text: o.text })),
    single: type === 'MULTI' ? '' : ans[0] || '', multi: type === 'MULTI' ? ans : [],
    analysis: p.analysis || '', difficulty: p.difficulty || 1, kpId: p.kpId, sourceQuote: p.sourceQuote
  })
  editOpen.value = true
}
function relabel() {
  // 选项增删后重新编号，并剔除失效的答案
  const old = e.options.map((o) => o.key)
  e.options.forEach((o, i) => { o.key = KEYS[i] })
  const map = Object.fromEntries(old.map((k, i) => [k, KEYS[i]]))
  e.single = map[e.single] || ''
  e.multi = e.multi.map((k) => map[k]).filter(Boolean)
}
function addOpt() { e.options.push({ key: KEYS[e.options.length], text: '' }) }
function removeOpt(i) {
  const k = e.options[i].key
  if (e.single === k) e.single = ''
  e.multi = e.multi.filter((x) => x !== k)
  e.options.splice(i, 1); relabel()
}
async function saveEdit() {
  if (!e.stem.trim()) return ElMessage.warning('题干不能为空')
  const choice = e.qType !== 'JUDGE'
  if (choice && e.options.some((o) => !o.text.trim())) return ElMessage.warning('选项内容不能为空')
  const answer = e.qType === 'MULTI' ? [...e.multi].sort().join(',') : e.single
  if (!answer) return ElMessage.warning('请选择答案')
  if (e.qType === 'MULTI' && e.multi.length < 2) return ElMessage.warning('多选题至少两个答案')
  saving.value = true
  try {
    const r = await http.put(`/ai/question-tasks/questions/${e.id}/approve-with-edit`, {
      stem: e.stem.trim(), options: choice ? JSON.stringify(e.options.map((o) => ({ key: o.key, text: o.text.trim() }))) : null,
      answer, analysis: e.analysis, difficulty: e.difficulty, kpId: e.kpId
    })
    ElMessage.success(r.edited ? '已修改并入库' : '内容未修改，已按直接通过入库')
    editOpen.value = false
    await load()
  } finally { saving.value = false }
}

async function review(p, action) { await http.put(`/questions/${p.id}/review`, { action, rejectReason: p._reason }); ElMessage.success(action === 'APPROVE' ? '已入库' : '已驳回'); await load() }
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 12px; }
.hd { display: flex; justify-content: space-between; align-items: center; }
.muted { color: #909399; font-size: 12px; }
.item { border-bottom: 1px dashed #e4e7ed; padding: 10px 0; }
.stem { font-weight: 500; margin-bottom: 6px; }
.opt { font-size: 13px; padding-left: 12px; line-height: 1.8; }
.opt.right { color: #67c23a; font-weight: 600; }
.src { font-size: 12px; color: #606266; background: #f8f8f8; padding: 6px 8px; margin: 6px 0; }
.ops { display: flex; gap: 8px; }
.ana { font-size: 12px; color: #606266; margin-top: 4px; }
.opts { width: 100%; }
.opt-row { display: flex; align-items: center; gap: 8px; margin-bottom: 6px; }
.opt-row .key { width: 18px; font-weight: 600; }
</style>
