<template>
  <div class="page">
    <el-card shadow="never">
      <template #header>
        <div class="hd">
          <span>试卷（被考试引用后锁定，不能修改）</span>
          <span>
            <el-button size="small" @click="openRandom">随机组卷</el-button>
            <el-button size="small" type="primary" @click="openManual">手工组卷</el-button>
          </span>
        </div>
      </template>
      <el-table :data="papers" size="small" border>
        <el-table-column prop="id" label="ID" width="55" />
        <el-table-column prop="title" label="试卷" min-width="220" />
        <el-table-column label="组卷方式" width="90"><template #default="{ row }">{{ row.composeMode === 'RANDOM' ? '随机' : '手工' }}</template></el-table-column>
        <el-table-column prop="questionCount" label="题数" width="60" />
        <el-table-column prop="totalScore" label="总分" width="70" />
        <el-table-column prop="passScore" label="及格线" width="70" />
        <el-table-column prop="durationMin" label="时长(分)" width="80" />
        <el-table-column label="状态" width="90"><template #default="{ row }"><el-tag size="small" :type="row.status === 'LOCKED' ? 'info' : 'success'">{{ row.status === 'LOCKED' ? '已锁定' : '草稿' }}</el-tag></template></el-table-column>
        <el-table-column label="操作" width="80"><template #default="{ row }"><el-button link type="primary" @click="view(row)">查看题目</el-button></template></el-table-column>
      </el-table>
    </el-card>

    <!-- 查看试卷 -->
    <el-drawer v-model="viewOpen" :title="detail ? `${detail.title}（${detail.totalScore} 分）` : '试卷'" size="60%">
      <template v-if="detail">
        <div class="meta">
          <el-tag size="small">{{ detail.composeMode === 'RANDOM' ? '随机组卷' : '手工组卷' }}</el-tag>
          <span>及格线 {{ detail.passScore }} 分 · 时长 {{ detail.durationMin }} 分钟 · 被 {{ detail.examCount }} 场考试引用</span>
        </div>
        <div class="types">
          <el-tag v-for="t in detail.typeSummary" :key="t.qType" size="small" effect="plain" :type="Q_TYPES[t.qType]?.tag">{{ Q_TYPES[t.qType]?.label }} {{ t.count }} 题 / {{ t.score }} 分</el-tag>
        </div>
        <div v-for="q in detail.questions" :key="q.questionId" class="dq">
          <div class="stem">{{ q.sortNo }}. <el-tag size="small" :type="Q_TYPES[q.qType]?.tag">{{ Q_TYPES[q.qType]?.label }}</el-tag> {{ q.stem }}<span class="sc">（{{ q.score }} 分）</span></div>
          <div v-for="o in parse(q.options)" :key="o.key" class="opt" :class="{ right: (q.answer || '').split(',').includes(o.key) }">{{ o.key }}. {{ o.text }}</div>
          <div v-if="q.qType === 'JUDGE'" class="ans">答案：{{ q.answer === 'T' ? '对' : '错' }}</div>
          <div v-else-if="q.qType === 'SHORT'" class="ans">得分要点：<span v-for="(p, i) in parse(q.scorePoints)" :key="i">{{ i + 1 }}) {{ p.point }}（{{ p.score }}） </span></div>
          <div v-else class="ans">答案：{{ q.answer }}</div>
          <div class="sub">知识点：{{ q.kpName || '—' }} · 难度 {{ q.difficulty }}</div>
        </div>
      </template>
    </el-drawer>

    <!-- 手工组卷 -->
    <el-dialog v-model="manualOpen" title="手工组卷" width="1080px" top="4vh">
      <el-row :gutter="12">
        <el-col :span="14">
          <div class="bar">
            <el-select v-model="f.qType" placeholder="题型" clearable size="small" @change="loadQs"><el-option v-for="(v, k) in Q_TYPES" :key="k" :label="v.label" :value="k" /></el-select>
            <el-select v-model="f.kpId" placeholder="知识点" clearable size="small" @change="loadQs"><el-option v-for="k in kps" :key="k.id" :label="k.name" :value="k.id" /></el-select>
            <el-input v-model="f.kw" placeholder="题干关键词" clearable size="small" class="kw" />
            <span class="tip">仅显示已审核题目，共 {{ shownQs.length }} 道</span>
          </div>
          <el-table :data="shownQs" size="small" border height="420">
            <el-table-column width="44">
              <template #default="{ row }"><el-checkbox :model-value="isPicked(row.id)" @change="(v) => toggle(row, v)" /></template>
            </el-table-column>
            <el-table-column prop="id" label="ID" width="50" />
            <el-table-column label="题型" width="64"><template #default="{ row }"><el-tag size="small" :type="Q_TYPES[typeOf(row)]?.tag">{{ Q_TYPES[typeOf(row)]?.label }}</el-tag></template></el-table-column>
            <el-table-column prop="stem" label="题干" min-width="220" show-overflow-tooltip />
            <el-table-column label="知识点" width="110" show-overflow-tooltip><template #default="{ row }">{{ kpName(row.kpId) }}</template></el-table-column>
            <el-table-column prop="difficulty" label="难度" width="52" />
          </el-table>
        </el-col>
        <el-col :span="10">
          <div class="picked-hd">
            <span>已选 {{ picked.length }} 题</span>
            <span class="total">总分 <b>{{ total }}</b> 分</span>
          </div>
          <div class="picked">
            <el-empty v-if="!picked.length" description="在左侧勾选题目" :image-size="50" />
            <div v-for="(p, i) in picked" :key="p.id" class="pk">
              <span class="no">{{ i + 1 }}</span>
              <el-tag size="small" :type="Q_TYPES[p.qType]?.tag">{{ Q_TYPES[p.qType]?.label }}</el-tag>
              <span class="pk-stem" :title="p.stem">{{ p.stem }}</span>
              <el-input-number v-model="p.score" :min="0.5" :max="100" :step="1" size="small" controls-position="right" class="pk-score" />
              <el-button link :disabled="i === 0" @click="move(i, -1)">上移</el-button>
              <el-button link type="danger" @click="picked.splice(i, 1)">移除</el-button>
            </div>
          </div>
          <el-form :model="mp" label-width="64px" size="small" class="mform">
            <el-form-item label="标题"><el-input v-model="mp.title" /></el-form-item>
            <el-form-item label="及格线"><el-input-number v-model="mp.passScore" :min="0" :max="total || 100" /> <span class="tip">&nbsp;建议为总分的 60%（{{ Math.round(total * 0.6) }}）</span></el-form-item>
            <el-form-item label="时长"><el-input-number v-model="mp.durationMin" :min="10" :max="300" /> &nbsp;分钟</el-form-item>
            <el-form-item label="批量分值">
              <span v-for="(v, k) in DEFAULT_SCORE" :key="k" class="batch">{{ Q_TYPES[k].label }}<el-input-number v-model="DEFAULT_SCORE[k]" :min="0.5" size="small" controls-position="right" class="bs" /></span>
              <el-button link type="primary" @click="applyDefault">应用到已选</el-button>
            </el-form-item>
          </el-form>
        </el-col>
      </el-row>
      <template #footer>
        <el-button @click="manualOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" :disabled="!picked.length" @click="saveManual">保存试卷（{{ picked.length }} 题 / {{ total }} 分）</el-button>
      </template>
    </el-dialog>

    <!-- 随机组卷 -->
    <el-dialog v-model="randOpen" title="随机组卷" width="600px">
      <el-form label-width="70px">
        <el-form-item label="标题"><el-input v-model="rp.title" /></el-form-item>
        <el-form-item v-for="r in rp.rules" :key="r.qType" :label="Q_TYPES[r.qType].label">
          <div class="rule">
            数量 <el-input-number v-model="r.count" :min="0" size="small" />
            每题 <el-input-number v-model="r.score" :min="0.5" size="small" /> 分
            <el-select v-model="r.difficulty" placeholder="难度不限" clearable size="small" class="diff"><el-option v-for="d in [1, 2, 3]" :key="d" :label="`难度 ${d}`" :value="d" /></el-select>
            <span class="tip">题库可用 {{ pool[r.qType] || 0 }}</span>
          </div>
        </el-form-item>
        <el-form-item label="总分"><b>{{ randTotal }}</b>&nbsp;分</el-form-item>
        <el-form-item label="及格线"><el-input-number v-model="rp.passScore" :min="0" /></el-form-item>
        <el-form-item label="时长"><el-input-number v-model="rp.durationMin" :min="10" /> &nbsp;分钟</el-form-item>
      </el-form>
      <template #footer><el-button @click="randOpen = false">取消</el-button><el-button type="primary" :loading="saving" @click="saveRandom">生成试卷</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'
import { Q_TYPES } from '@/utils/dict'

// 后端 Question 的 qType 字段可能被序列化为 qtype，两种都兼容
const typeOf = (q) => q.qType ?? q.qtype
const parse = (s) => { try { return (typeof s === 'string' ? JSON.parse(s) : s) || [] } catch (e) { return [] } }

const papers = ref([])
const kps = ref([])
const allQs = ref([])          // 已审核题目（随机组卷统计可用题量用）
const qs = ref([])             // 手工组卷当前筛选结果
const f = reactive({ qType: '', kpId: null, kw: '' })
const picked = ref([])
const DEFAULT_SCORE = reactive({ SINGLE: 6, MULTI: 8, JUDGE: 4, SHORT: 15 })
const mp = reactive({ title: '', passScore: 60, durationMin: 60 })
const manualOpen = ref(false)
const randOpen = ref(false)
const viewOpen = ref(false)
const detail = ref(null)
const saving = ref(false)
const rp = reactive({
  title: '', passScore: 60, durationMin: 60,
  rules: [
    { qType: 'SINGLE', count: 5, score: 6, difficulty: null },
    { qType: 'MULTI', count: 3, score: 8, difficulty: null },
    { qType: 'JUDGE', count: 4, score: 4, difficulty: null },
    { qType: 'SHORT', count: 2, score: 15, difficulty: null }
  ]
})

const shownQs = computed(() => (f.kw ? qs.value.filter((q) => (q.stem || '').includes(f.kw)) : qs.value))
const total = computed(() => Math.round(picked.value.reduce((s, p) => s + Number(p.score || 0), 0) * 10) / 10)
const randTotal = computed(() => rp.rules.reduce((s, r) => s + r.count * r.score, 0))
const pool = computed(() => {
  const m = {}
  allQs.value.forEach((q) => { const t = typeOf(q); m[t] = (m[t] || 0) + 1 })
  return m
})
const kpName = (id) => kps.value.find((k) => k.id === id)?.name || '—'
const isPicked = (id) => picked.value.some((p) => p.id === id)

const loadPapers = async () => { papers.value = await http.get('/papers') }
async function loadQs() {
  const params = { reviewStatus: 'APPROVED' }
  if (f.qType) params.qType = f.qType
  if (f.kpId) params.kpId = f.kpId
  qs.value = await http.get('/questions', { params })
}
onMounted(async () => {
  await loadPapers()
  kps.value = (await http.get('/knowledge-points')).filter((k) => k.parentId !== 0)
})

function toggle(row, v) {
  if (v) picked.value.push({ id: row.id, qType: typeOf(row), stem: row.stem, score: DEFAULT_SCORE[typeOf(row)] || 5 })
  else picked.value = picked.value.filter((p) => p.id !== row.id)
}
function move(i, d) { const a = picked.value; const [x] = a.splice(i, 1); a.splice(i + d, 0, x) }
function applyDefault() { picked.value.forEach((p) => (p.score = DEFAULT_SCORE[p.qType] || p.score)) }

async function openManual() {
  Object.assign(f, { qType: '', kpId: null, kw: '' })
  Object.assign(mp, { title: `手工组卷试卷 ${new Date().toLocaleDateString()}`, passScore: 60, durationMin: 60 })
  picked.value = []
  await loadQs()
  manualOpen.value = true
}
async function saveManual() {
  if (!mp.title.trim()) return ElMessage.warning('请填写试卷标题')
  if (mp.passScore > total.value) return ElMessage.warning('及格线不能高于总分')
  saving.value = true
  try {
    const r = await http.post('/papers', {
      title: mp.title, passScore: mp.passScore, durationMin: mp.durationMin,
      questionIds: picked.value.map((p) => p.id), scores: picked.value.map((p) => Number(p.score))
    })
    ElMessage.success(`已保存试卷：${r.questionCount} 题，共 ${r.totalScore} 分`)
    manualOpen.value = false
    await loadPapers()
  } finally { saving.value = false }
}

async function openRandom() {
  rp.title = `随机组卷试卷 ${new Date().toLocaleDateString()}`
  allQs.value = await http.get('/questions', { params: { reviewStatus: 'APPROVED' } })
  randOpen.value = true
}
async function saveRandom() {
  const rules = rp.rules.filter((x) => x.count > 0).map((x) => ({ qType: x.qType, count: x.count, score: x.score, difficulty: x.difficulty || null }))
  if (!rules.length) return ElMessage.warning('至少设置一种题型的数量')
  if (rp.passScore > randTotal.value) return ElMessage.warning('及格线不能高于总分')
  saving.value = true
  try {
    const r = await http.post('/papers/random', { title: rp.title, passScore: rp.passScore, durationMin: rp.durationMin, rules })
    ElMessage.success(`已生成试卷：${r.questionCount} 题，共 ${r.totalScore} 分`)
    randOpen.value = false
    await loadPapers()
  } finally { saving.value = false }
}

async function view(row) {
  detail.value = await http.get(`/papers/${row.id}`)
  viewOpen.value = true
}
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 12px; }
.hd { display: flex; justify-content: space-between; align-items: center; }
.bar { display: flex; gap: 8px; margin-bottom: 8px; align-items: center; }
.bar .el-select { width: 120px; }
.kw { width: 140px; }
.tip { font-size: 12px; color: #909399; }
.picked-hd { display: flex; justify-content: space-between; align-items: center; height: 24px; margin-bottom: 8px; font-size: 13px; }
.total b { font-size: 18px; color: #1f5fbf; }
.picked { border: 1px solid #ebeef5; border-radius: 4px; height: 230px; overflow-y: auto; padding: 4px 6px; }
.pk { display: flex; align-items: center; gap: 6px; padding: 4px 0; border-bottom: 1px dashed #ebeef5; font-size: 12px; }
.pk .no { width: 18px; color: #909399; text-align: right; }
.pk-stem { flex: 1; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.pk-score { width: 86px; }
.mform { margin-top: 10px; }
.batch { display: inline-flex; align-items: center; gap: 2px; margin-right: 6px; font-size: 12px; }
.bs { width: 70px; }
.rule { display: flex; gap: 6px; align-items: center; flex-wrap: wrap; }
.diff { width: 110px; }
.meta { display: flex; gap: 8px; align-items: center; font-size: 13px; color: #606266; margin-bottom: 8px; }
.types { display: flex; gap: 6px; margin-bottom: 10px; flex-wrap: wrap; }
.dq { border-bottom: 1px dashed #e4e7ed; padding: 8px 0; }
.stem { font-weight: 600; }
.sc { color: #909399; font-weight: 400; }
.opt { font-size: 13px; padding-left: 18px; }
.opt.right { color: #16a34a; font-weight: 600; }
.ans { font-size: 13px; color: #16a34a; margin-top: 4px; }
.sub { font-size: 12px; color: #909399; }
</style>
