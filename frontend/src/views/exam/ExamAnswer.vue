<template>
  <div class="exam" v-if="v">
    <div class="top">
      <div class="title">{{ v.title }}</div>
      <div class="meta">
        <template v-if="v.status === 'ANSWERING'">
          <span :class="['clock', left < 300 && 'warn']">剩余 {{ fmt(left) }}</span>
          <el-tag :type="v.switchCount ? 'warning' : 'info'">切屏 {{ v.switchCount }} / {{ v.maxSwitch }}</el-tag>
          <span class="muted">{{ saving ? '保存中…' : '答案已自动保存' }}</span>
          <el-button type="primary" @click="submit()">交卷</el-button>
        </template>
        <template v-else>
          <el-tag type="success">{{ STATUS[v.status] }}</el-tag>
          <b v-if="v.totalScore !== null">总分 {{ v.totalScore }}</b>
          <el-button @click="router.push('/practice')">返回</el-button>
        </template>
      </div>
    </div>
    <div class="body">
      <div class="nav">
        <div class="nav-title">答题卡</div>
        <span v-for="q in v.questions" :key="q.questionId" :class="['dot', q.answer && 'done', cur === q.sortNo && 'cur']" @click="go(q.sortNo)">{{ q.sortNo }}</span>
      </div>
      <div class="qs">
        <div v-for="q in v.questions" :key="q.questionId" :id="'q' + q.sortNo" class="q">
          <div class="stem"><b>{{ q.sortNo }}.</b> <el-tag size="small">{{ QT[q.qType] }}</el-tag> {{ q.stem }} <span class="muted">（{{ q.score }} 分）</span></div>
          <el-radio-group v-if="q.qType === 'SINGLE'" v-model="q.answer" :disabled="ro" class="col" @change="save(q)">
            <el-radio v-for="o in q.options" :key="o.key" :value="o.key">{{ o.text }}</el-radio>
          </el-radio-group>
          <el-checkbox-group v-else-if="q.qType === 'MULTI'" :model-value="(q.answer || '').split(',').filter(Boolean)" :disabled="ro" class="col"
            @update:model-value="(val) => { q.answer = [...val].sort().join(','); save(q) }">
            <el-checkbox v-for="o in q.options" :key="o.key" :value="o.key">{{ o.text }}</el-checkbox>
          </el-checkbox-group>
          <el-radio-group v-else-if="q.qType === 'JUDGE'" v-model="q.answer" :disabled="ro" @change="save(q)">
            <el-radio value="T">正确</el-radio><el-radio value="F">错误</el-radio>
          </el-radio-group>
          <el-input v-else v-model="q.answer" type="textarea" :rows="4" :disabled="ro" maxlength="2000" @blur="save(q)" />
          <div v-if="ro && 'finalScore' in q" class="result">得分 {{ q.finalScore ?? '待复核' }}<span v-if="q.correctAnswer && q.qType !== 'SHORT'">；正确答案 {{ q.correctAnswer }}</span></div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'

const QT = { SINGLE: '单选', MULTI: '多选', JUDGE: '判断', SHORT: '简答' }
const STATUS = { SUBMITTED: '已交卷', REVIEWING: '阅卷中', GRADED: '已评分' }
const route = useRoute()
const router = useRouter()
const v = ref(null)
const left = ref(0)
const cur = ref(1)
const saving = ref(false)
const ro = computed(() => v.value?.status !== 'ANSWERING')
let timer
let offset = 0
const fmt = (s) => `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`

async function load() {
  v.value = await http.get(`/exam-records/${route.params.recordId}`)
  offset = new Date(v.value.serverTime.replace(' ', 'T')) - Date.now()   // 以服务端时间为准计时
  tick()
}
function tick() {
  if (!v.value?.deadlineAt) return
  left.value = Math.max(0, Math.floor((new Date(v.value.deadlineAt.replace(' ', 'T')) - (Date.now() + offset)) / 1000))
  if (left.value === 0 && v.value.status === 'ANSWERING') submit(true)
}
async function save(q) {
  saving.value = true
  try { await http.put(`/exam-records/${v.value.recordId}/answers`, { questionId: q.questionId, answer: q.answer }) } finally { saving.value = false }
}
async function submit(auto) {
  if (!auto) {
    const blank = v.value.questions.filter((q) => !q.answer).length
    await ElMessageBox.confirm(blank ? `还有 ${blank} 题未作答，确定交卷？` : '确定交卷？', '交卷', { type: 'warning' })
  }
  await http.post(`/exam-records/${v.value.recordId}/submit`)
  ElMessage.success(auto ? '时间到，已自动交卷' : '已交卷')
  await load()
}
async function onVisibility() {
  if (!document.hidden || v.value?.status !== 'ANSWERING') return
  const r = await http.post(`/exam-records/${v.value.recordId}/switch`)
  v.value.switchCount = r.switchCount
  if (r.forced) { ElMessage.error('切屏次数超过上限，已强制交卷'); await load() } else ElMessage.warning(`检测到切屏（${r.switchCount}/${r.maxSwitch}）`)
}
function go(n) { cur.value = n; document.getElementById('q' + n)?.scrollIntoView({ behavior: 'smooth' }) }
onMounted(async () => { await load(); timer = setInterval(tick, 1000); document.addEventListener('visibilitychange', onVisibility) })
onBeforeUnmount(() => { clearInterval(timer); document.removeEventListener('visibilitychange', onVisibility) })
</script>

<style scoped>
.exam { min-height: 100vh; background: #f5f7fa; }
.top { position: sticky; top: 0; z-index: 2; display: flex; justify-content: space-between; align-items: center; padding: 12px 24px; background: #fff; box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06); }
.title { font-size: 18px; font-weight: 600; }
.meta { display: flex; gap: 12px; align-items: center; }
.clock { font-size: 18px; font-weight: 600; color: #409eff; font-variant-numeric: tabular-nums; }
.clock.warn { color: #f56c6c; }
.muted { color: #909399; font-size: 12px; }
.body { display: grid; grid-template-columns: 200px 1fr; gap: 16px; max-width: 1100px; margin: 16px auto; padding: 0 16px; }
.nav { background: #fff; padding: 12px; border-radius: 6px; align-self: start; position: sticky; top: 76px; }
.nav-title { font-size: 13px; color: #606266; margin-bottom: 8px; }
.dot { display: inline-flex; width: 30px; height: 30px; align-items: center; justify-content: center; margin: 3px; border: 1px solid #dcdfe6; border-radius: 4px; cursor: pointer; font-size: 12px; }
.dot.done { background: #ecf5ff; border-color: #409eff; color: #409eff; }
.dot.cur { outline: 2px solid #409eff; }
.q { background: #fff; padding: 16px; border-radius: 6px; margin-bottom: 12px; }
.stem { margin-bottom: 10px; line-height: 1.7; }
.col { display: flex; flex-direction: column; align-items: flex-start; gap: 6px; }
.result { margin-top: 8px; color: #67c23a; font-size: 13px; }
@media (max-width: 760px) { .body { grid-template-columns: 1fr; } .nav { position: static; } }
</style>
