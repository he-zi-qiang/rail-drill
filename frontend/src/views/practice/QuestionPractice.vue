<template>
  <div class="page">
    <!-- 1. 选题 -->
    <template v-if="phase === 'setup'">
      <el-row :gutter="12">
        <el-col :xs="12" :sm="6" v-for="c in cards" :key="c.label">
          <el-card shadow="never" class="stat"><div class="muted">{{ c.label }}</div><div class="num">{{ c.value }}<small>{{ c.unit }}</small></div></el-card>
        </el-col>
      </el-row>
      <el-row :gutter="12">
        <el-col :xs="24" :md="14">
          <el-card shadow="never">
            <template #header>开始练习</template>
            <el-form :model="form" label-width="80px">
              <el-form-item label="练习范围">
                <el-radio-group v-model="form.mode">
                  <el-radio-button value="NORMAL">题库随机</el-radio-button>
                  <el-radio-button value="WRONG">错题重练（{{ stats.wrongCount ?? 0 }}）</el-radio-button>
                </el-radio-group>
              </el-form-item>
              <el-form-item label="知识点">
                <el-select v-model="form.kpId" clearable placeholder="全部知识点" style="width: 280px">
                  <el-option v-for="k in kps" :key="k.id" :value="k.id" :label="(k.parentId ? '　' : '') + k.name + `（${k.available} 题）`" />
                </el-select>
              </el-form-item>
              <el-form-item label="题型">
                <el-radio-group v-model="form.qType">
                  <el-radio-button value="">全部</el-radio-button>
                  <el-radio-button v-for="(v, k) in Q_TYPES" :key="k" :value="k">{{ v.label }}</el-radio-button>
                </el-radio-group>
              </el-form-item>
              <el-form-item label="题量"><el-input-number v-model="form.count" :min="1" :max="50" /></el-form-item>
              <el-form-item><el-button type="primary" :loading="loading" @click="start">开始练习</el-button></el-form-item>
            </el-form>
            <div class="muted">练习不计入考试成绩；客观题即时判分，答错自动进入错题本，在练习中连续答对 2 次即视为已掌握。</div>
          </el-card>
        </el-col>
        <el-col :xs="24" :md="10">
          <el-card shadow="never">
            <template #header>近 7 天练习</template>
            <div ref="chartEl" class="chart"></div>
          </el-card>
        </el-col>
      </el-row>
      <el-card shadow="never">
        <template #header>知识点掌握情况</template>
        <el-table :data="kps" size="small" border>
          <el-table-column label="知识点" min-width="180"><template #default="{ row }"><span :class="{ child: row.parentId }">{{ row.name }}</span></template></el-table-column>
          <el-table-column prop="available" label="可练题数" width="90" />
          <el-table-column prop="practiced" label="已练题数" width="90" />
          <el-table-column label="正确率" width="180">
            <template #default="{ row }">
              <el-progress v-if="row.correctRate !== null" :percentage="row.correctRate" :status="row.correctRate >= 80 ? 'success' : row.correctRate < 60 ? 'exception' : ''" />
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="90">
            <template #default="{ row }"><el-button link type="primary" :disabled="!row.available" @click="quick(row)">练这个</el-button></template>
          </el-table-column>
        </el-table>
      </el-card>
    </template>

    <!-- 2. 作答 -->
    <el-card v-else-if="phase === 'answer' && cur" shadow="never">
      <template #header>
        <div class="hd">
          <span>{{ mode === 'WRONG' ? '错题重练' : '题库练习' }} · 第 {{ idx + 1 }} / {{ questions.length }} 题</span>
          <span class="muted">已答 {{ results.length }}，答对 {{ rightCount }}</span>
        </div>
      </template>
      <el-progress :percentage="Math.round((idx / questions.length) * 100)" :show-text="false" class="mb" />
      <div class="stem">
        <el-tag size="small" :type="Q_TYPES[cur.qType]?.tag">{{ Q_TYPES[cur.qType]?.label }}</el-tag>
        <el-tag v-if="cur.kpName" size="small" type="info" effect="plain">{{ cur.kpName }}</el-tag>
        <span>{{ cur.stem }}</span>
      </div>
      <el-radio-group v-if="cur.qType === 'SINGLE'" v-model="answer" :disabled="!!fb" class="col">
        <el-radio v-for="o in cur.options" :key="o.key" :value="o.key">{{ o.key }}. {{ o.text }}</el-radio>
      </el-radio-group>
      <el-checkbox-group v-else-if="cur.qType === 'MULTI'" v-model="multi" :disabled="!!fb" class="col">
        <el-checkbox v-for="o in cur.options" :key="o.key" :value="o.key">{{ o.key }}. {{ o.text }}</el-checkbox>
      </el-checkbox-group>
      <el-radio-group v-else-if="cur.qType === 'JUDGE'" v-model="answer" :disabled="!!fb">
        <el-radio value="T">正确</el-radio><el-radio value="F">错误</el-radio>
      </el-radio-group>
      <el-input v-else v-model="answer" type="textarea" :rows="5" maxlength="2000" show-word-limit :disabled="!!fb" placeholder="请作答；简答题不判对错，提交后对照参考要点自评" />

      <div v-if="fb" class="fb" :class="fb.correct === true ? 'ok' : fb.correct === false ? 'bad' : 'ref'">
        <div class="fb-title">
          <template v-if="fb.correct === true">回答正确</template>
          <template v-else-if="fb.correct === false">回答错误，你的答案 {{ fmt(fb.myAnswer) }}，正确答案 {{ fmt(fb.rightAnswer) }}</template>
          <template v-else>参考得分要点</template>
        </div>
        <ul v-if="fb.scorePoints" class="pts">
          <li v-for="(p, i) in fb.scorePoints" :key="i">{{ p.point }}（{{ p.score }} 分）<span class="muted" v-if="p.keywords?.length">关键词：{{ p.keywords.join('、') }}</span></li>
        </ul>
        <div v-if="fb.analysis"><b>解析：</b>{{ fb.analysis }}</div>
        <div v-for="b in fb.basis" :key="b.clauseCode" class="basis"><el-tag size="small" effect="plain">{{ b.clauseCode }}</el-tag> {{ b.content }}</div>
        <div v-if="fb.wrongBook" class="muted">
          错题本：已错 {{ fb.wrongBook.wrongCount }} 次，
          <template v-if="fb.wrongBook.mastered">已掌握</template>
          <template v-else>连续答对 {{ fb.wrongBook.rightStreak }} / {{ fb.wrongBook.masterStreak }} 次后标记为已掌握</template>
        </div>
      </div>

      <div class="ops">
        <el-button @click="quit">结束练习</el-button>
        <el-button v-if="!fb" type="primary" :loading="loading" @click="submit">提交答案</el-button>
        <el-button v-else type="primary" @click="next">{{ idx + 1 < questions.length ? '下一题' : '查看小结' }}</el-button>
      </div>
    </el-card>

    <!-- 3. 小结 -->
    <el-card v-else-if="phase === 'summary'" shadow="never">
      <template #header>练习小结</template>
      <el-result :icon="rate === null || rate >= 80 ? 'success' : rate >= 60 ? 'warning' : 'error'"
                 :title="rate === null ? `完成 ${results.length} 题` : `正确率 ${rate}%`"
                 :sub-title="`共作答 ${results.length} 题，客观题答对 ${rightCount} / ${judgedCount}，答错 ${judgedCount - rightCount} 题已记入错题本`" />
      <el-table :data="results" size="small" border>
        <el-table-column type="index" label="#" width="50" />
        <el-table-column label="题型" width="70"><template #default="{ row }">{{ Q_TYPES[row.qType]?.label }}</template></el-table-column>
        <el-table-column prop="stem" label="题干" min-width="260" show-overflow-tooltip />
        <el-table-column label="我的答案" width="100"><template #default="{ row }">{{ row.qType === 'SHORT' ? '（简答）' : fmt(row.myAnswer) }}</template></el-table-column>
        <el-table-column label="正确答案" width="100"><template #default="{ row }">{{ fmt(row.rightAnswer) || '—' }}</template></el-table-column>
        <el-table-column label="结果" width="80">
          <template #default="{ row }"><el-tag size="small" :type="row.correct === true ? 'success' : row.correct === false ? 'danger' : 'info'">{{ row.correct === true ? '正确' : row.correct === false ? '错误' : '自评' }}</el-tag></template>
        </el-table-column>
      </el-table>
      <div class="ops">
        <el-button @click="router.push('/practice/wrong-book')">查看错题本</el-button>
        <el-button type="primary" @click="backToSetup">再练一组</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import * as echarts from 'echarts'
import { getPracticeKps, getPracticeStats, createPracticeSession, submitPracticeAnswer } from '@/api/practice'
import { Q_TYPES } from '@/utils/dict'

const route = useRoute()
const router = useRouter()
const phase = ref('setup')
const loading = ref(false)
const kps = ref([])
const stats = ref({})
const form = reactive({ mode: 'NORMAL', kpId: null, qType: '', count: 10 })

const cards = computed(() => [
  { label: '累计练习', value: stats.value.total ?? 0, unit: ' 题次' },
  { label: '客观题正确率', value: stats.value.correctRate ?? '—', unit: stats.value.correctRate == null ? '' : '%' },
  { label: '待巩固错题', value: stats.value.wrongCount ?? 0, unit: ' 题' },
  { label: '已掌握错题', value: stats.value.masteredCount ?? 0, unit: ' 题' }
])

// 练习会话
const mode = ref('NORMAL')
const sessionId = ref('')
const questions = ref([])
const idx = ref(0)
const answer = ref('')
const multi = ref([])
const fb = ref(null)
const results = ref([])
const cur = computed(() => questions.value[idx.value])
const judgedCount = computed(() => results.value.filter((r) => r.correct !== null).length)
const rightCount = computed(() => results.value.filter((r) => r.correct === true).length)
const rate = computed(() => (judgedCount.value ? Math.round((rightCount.value * 1000) / judgedCount.value) / 10 : null))

const fmt = (a) => (a === 'T' ? '正确' : a === 'F' ? '错误' : a || '')

// 近 7 天练习图
const chartEl = ref(null)
let chart = null
function drawChart() {
  if (!chartEl.value || !stats.value.daily) return
  if (!chart) chart = echarts.init(chartEl.value)
  const d = stats.value.daily
  chart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['练习题数', '答对'], bottom: 0 },
    grid: { left: 36, right: 12, top: 16, bottom: 40 },
    xAxis: { type: 'category', data: d.map((x) => x.date.slice(5)) },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      { name: '练习题数', type: 'bar', data: d.map((x) => x.count), itemStyle: { color: '#1f5fbf' }, barMaxWidth: 24 },
      { name: '答对', type: 'line', data: d.map((x) => x.correct), itemStyle: { color: '#16a34a' }, smooth: true }
    ]
  })
}
const onResize = () => chart && chart.resize()

async function loadSetup() {
  const [k, s] = await Promise.all([getPracticeKps(), getPracticeStats()])
  kps.value = k
  stats.value = s
  await nextTick()
  drawChart()
}

onMounted(async () => {
  window.addEventListener('resize', onResize)
  if (route.query.mode === 'WRONG') form.mode = 'WRONG'
  if (route.query.kpId) form.kpId = Number(route.query.kpId)
  await loadSetup()
  if (route.query.mode === 'WRONG') start()
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  chart && chart.dispose()
})

function quick(row) {
  form.mode = 'NORMAL'
  form.kpId = row.id
  start()
}

async function start() {
  loading.value = true
  try {
    const s = await createPracticeSession({ kpId: form.kpId || null, qType: form.qType || null, count: form.count, mode: form.mode })
    if (s.questions.length < form.count) ElMessage.info(`符合条件的题目共 ${s.questions.length} 道`)
    mode.value = s.mode
    sessionId.value = s.sessionId
    questions.value = s.questions
    idx.value = 0
    results.value = []
    resetAnswer()
    chart && chart.dispose()
    chart = null
    phase.value = 'answer'
  } finally {
    loading.value = false
  }
}

function resetAnswer() {
  answer.value = ''
  multi.value = []
  fb.value = null
}

async function submit() {
  const q = cur.value
  const a = q.qType === 'MULTI' ? [...multi.value].sort().join(',') : (answer.value || '').trim()
  if (!a && q.qType !== 'SHORT') return ElMessage.warning('请先作答')
  if (!a && q.qType === 'SHORT') return ElMessage.warning('请填写答案后再查看参考要点')
  loading.value = true
  try {
    const r = await submitPracticeAnswer({ questionId: q.id, answer: a, sessionId: sessionId.value })
    fb.value = r
    results.value.push({ ...r, stem: q.stem })
  } finally {
    loading.value = false
  }
}

function next() {
  if (idx.value + 1 < questions.value.length) {
    idx.value++
    resetAnswer()
  } else {
    phase.value = 'summary'
  }
}

async function quit() {
  if (!results.value.length) return backToSetup()
  await ElMessageBox.confirm('结束本组练习并查看小结？', '结束练习')
  phase.value = 'summary'
}

async function backToSetup() {
  phase.value = 'setup'
  if (route.query.mode) router.replace({ query: {} })
  await loadSetup()
}
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 12px; }
.hd { display: flex; justify-content: space-between; align-items: center; }
.muted { color: #909399; font-size: 12px; }
.stat .num { font-size: 24px; font-weight: 600; margin-top: 4px; }
.stat .num small { font-size: 12px; font-weight: normal; color: #909399; }
.chart { height: 260px; }
.child { padding-left: 16px; }
.mb { margin-bottom: 12px; }
.stem { display: flex; gap: 6px; align-items: flex-start; flex-wrap: wrap; font-size: 15px; margin-bottom: 12px; line-height: 1.6; }
.col { display: flex; flex-direction: column; align-items: flex-start; gap: 6px; }
.fb { margin-top: 14px; padding: 10px 12px; border-radius: 4px; line-height: 1.8; font-size: 13px; }
.fb.ok { background: #f0f9eb; border-left: 3px solid #67c23a; }
.fb.bad { background: #fef0f0; border-left: 3px solid #f56c6c; }
.fb.ref { background: #f4f4f5; border-left: 3px solid #909399; }
.fb-title { font-weight: 600; margin-bottom: 4px; }
.pts { margin: 4px 0; padding-left: 18px; }
.basis { margin-top: 4px; }
.ops { margin-top: 16px; display: flex; gap: 8px; justify-content: flex-end; }
</style>
