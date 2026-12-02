<template>
  <div class="page">
    <el-card shadow="never">
      <template #header><div class="hd"><span>考试（点击一行查看答卷）</span><el-button type="primary" size="small" @click="pubOpen = true">发布考试</el-button></div></template>
      <el-table ref="examTable" :data="exams" size="small" border highlight-current-row @current-change="select">
        <el-table-column prop="id" label="ID" width="55" />
        <el-table-column prop="title" label="考试" min-width="220" />
        <el-table-column label="时间" min-width="250"><template #default="{ row }">{{ row.startTime }} 至 {{ row.endTime }}</template></el-table-column>
        <el-table-column prop="candidates" label="考生" width="60" />
        <el-table-column prop="status" label="状态" width="130" />
      </el-table>
    </el-card>
    <el-card v-if="exam" shadow="never">
      <template #header>
        <div class="hd">
          <span>{{ exam.title }} · 答卷<el-tag v-if="exam.parentExamId" size="small" type="info" class="ml">补考</el-tag></span>
          <span>
            <el-button size="small" type="success" @click="publishScores">发布成绩</el-button>
            <el-tooltip :disabled="exam.status === 'SCORE_PUBLISHED'" content="原考试成绩发布后才能发起补考" placement="top">
              <span class="ml"><el-button size="small" type="warning" :disabled="exam.status !== 'SCORE_PUBLISHED'" @click="openRetake">发起补考</el-button></span>
            </el-tooltip>
          </span>
        </div>
      </template>
      <el-table :data="records" size="small" border>
        <el-table-column prop="student" label="学员" width="80" />
        <el-table-column prop="status" label="状态" width="100" />
        <el-table-column label="交卷方式" width="90"><template #default="{ row }">{{ { MANUAL: '主动', AUTO: '到时自动', FORCE: '切屏强制' }[row.submitType] || '—' }}</template></el-table-column>
        <el-table-column prop="switchCount" label="切屏" width="60" />
        <el-table-column prop="objectiveScore" label="客观题" width="70" />
        <el-table-column prop="subjectiveScore" label="主观题" width="70" />
        <el-table-column prop="totalScore" label="总分" width="70" />
        <el-table-column label="已发布" width="70"><template #default="{ row }">{{ row.published ? '是' : '否' }}</template></el-table-column>
        <el-table-column label="操作" width="100"><template #default="{ row }"><el-button v-if="row.status === 'REVIEWING'" link type="primary" @click="openReview(row)">复核简答题</el-button></template></el-table-column>
      </el-table>
    </el-card>
    <el-drawer v-model="drawer" :title="`复核：${rv?.student || ''}`" size="55%">
      <div v-for="q in shorts" :key="q.detailId" class="rq">
        <div class="stem">{{ q.stem }}（{{ q.score }} 分）</div>
        <div class="ans"><b>学员答案：</b>{{ q.answer || '（未作答）' }}</div>
        <el-table :data="parse(q.aiComment)" size="small" border class="pts">
          <el-table-column prop="point" label="得分要点" min-width="160" />
          <el-table-column label="判定" width="80"><template #default="{ row }">{{ { HIT: '命中', PARTIAL: '部分', MISS: '未命中' }[row.result] }}</template></el-table-column>
          <el-table-column label="建议分" width="80"><template #default="{ row }">{{ row.score }} / {{ row.max }}</template></el-table-column>
          <el-table-column prop="evidence" label="证据（学员原话）" min-width="120" />
        </el-table>
        <div class="ops">
          <el-tag size="small" :type="q.scoreSource === 'AI' ? 'warning' : 'info'">{{ q.scoreSource === 'AI' ? 'AI 初评' : '规则估分' }} {{ q.aiScore }}</el-tag>
          <el-input-number v-model="q._score" :min="0" :max="Number(q.score)" :step="0.5" size="small" />
          <el-button size="small" type="primary" :disabled="q.gradeStatus === 'CONFIRMED'" @click="review(q)">{{ q.gradeStatus === 'CONFIRMED' ? '已复核' : '确认得分' }}</el-button>
        </div>
      </div>
    </el-drawer>
    <el-dialog v-model="rtOpen" :title="`发起补考：${exam?.title || ''}`" width="620px">
      <template v-if="rt">
        <el-alert type="info" :closable="false" show-icon class="rt-tip"
          :title="`补考沿用原考试的试卷与及格线（${rt.passScore} 分），考生为原考试不及格或缺考者；已在补考名单中的学员不重复列入。`" />
        <el-table :data="rt.candidates" size="small" border max-height="240" empty-text="没有需要补考的考生">
          <el-table-column prop="name" label="学员" width="90" />
          <el-table-column prop="dept" label="部门" width="120" />
          <el-table-column label="原因" width="90"><template #default="{ row }"><el-tag size="small" :type="row.reason === 'FAIL' ? 'danger' : 'info'">{{ row.reason === 'FAIL' ? '不及格' : '缺考' }}</el-tag></template></el-table-column>
          <el-table-column label="原成绩" min-width="80"><template #default="{ row }">{{ row.totalScore ?? '—' }}</template></el-table-column>
        </el-table>
        <div v-if="rt.retakes.length" class="rt-old">已有补考：<span v-for="x in rt.retakes" :key="x.id">{{ x.title }}（{{ x.candidates }} 人）；</span></div>
        <el-form :model="rtf" label-width="70px" class="rt-form">
          <el-form-item label="名称"><el-input v-model="rtf.title" /></el-form-item>
          <el-form-item label="开始"><el-date-picker v-model="rtf.startTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
          <el-form-item label="结束"><el-date-picker v-model="rtf.endTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
        </el-form>
      </template>
      <template #footer>
        <el-button @click="rtOpen = false">取消</el-button>
        <el-button type="primary" :disabled="!rt || !rt.candidates.length" @click="createRetake">发起补考（{{ rt?.candidates.length || 0 }} 人）</el-button>
      </template>
    </el-dialog>
    <el-dialog v-model="pubOpen" title="发布考试" width="520px">
      <el-form :model="pub" label-width="80px">
        <el-form-item label="名称"><el-input v-model="pub.title" /></el-form-item>
        <el-form-item label="试卷"><el-select v-model="pub.paperId"><el-option v-for="p in papers" :key="p.id" :label="`${p.title}（${p.totalScore} 分）`" :value="p.id" /></el-select></el-form-item>
        <el-form-item label="开始"><el-date-picker v-model="pub.startTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
        <el-form-item label="结束"><el-date-picker v-model="pub.endTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" /></el-form-item>
        <el-form-item label="切屏上限"><el-input-number v-model="pub.maxSwitch" :min="0" :max="20" /></el-form-item>
        <el-form-item label="考生"><el-select v-model="pub.userIds" multiple><el-option v-for="u in students" :key="u.id" :label="`${u.realName}（${u.dept}）`" :value="Number(u.id)" /></el-select></el-form-item>
      </el-form>
      <template #footer><el-button @click="pubOpen = false">取消</el-button><el-button type="primary" @click="publish">发布</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'

const exams = ref([])
const exam = ref(null)
const examTable = ref(null)
const records = ref([])
const drawer = ref(false)
const rv = ref(null)
const papers = ref([])
const pubOpen = ref(false)
const students = ref([])
const pub = reactive({ title: '站务员理论考试', paperId: 1, startTime: '', endTime: '', maxSwitch: 3, userIds: [] })
const shorts = computed(() => (rv.value?.questions || []).filter((q) => q.qType === 'SHORT'))
const parse = (s) => { try { return JSON.parse(s) || [] } catch (e) { return [] } }
const load = async () => { exams.value = await http.get('/exams') }
onMounted(async () => { await load(); papers.value = await http.get('/papers'); students.value = await http.get('/system/students') })
async function select(row) { if (!row) return; exam.value = row; records.value = await http.get(`/exams/${row.id}/records`) }
async function openReview(row) {
  rv.value = await http.get(`/exam-records/${row.recordId}`)
  rv.value.questions.forEach((q) => (q._score = Number(q.finalScore ?? q.aiScore ?? 0)))
  drawer.value = true
}
async function review(q) {
  const r = await http.put(`/answer-details/${q.detailId}/review`, { score: q._score })
  q.gradeStatus = 'CONFIRMED'
  ElMessage.success('已确认')
  if (r.recordStatus === 'GRADED') { drawer.value = false; await select(exam.value) }
}
async function publishScores() {
  const id = exam.value.id
  const r = await http.post(`/exams/${id}/publish-scores`)
  ElMessage.success(`已发布 ${r.published} 份成绩`)
  // 重新拉取考试列表并重新选中当前考试，使 exam 指向含新状态的对象：状态列刷新、“发起补考”按钮立即可用
  await load()
  const fresh = exams.value.find(x => x.id === id)
  if (!fresh) return
  exam.value = fresh
  if (examTable.value) examTable.value.setCurrentRow(fresh) // 会触发 current-change → select 刷新答卷
  else await select(fresh)
}
// ---------- 补考 ----------
const rtOpen = ref(false)
const rt = ref(null)
const rtf = reactive({ title: '', startTime: '', endTime: '' })
async function openRetake() {
  rt.value = await http.get(`/exams/${exam.value.id}/retake-candidates`)
  Object.assign(rtf, { title: `${exam.value.title}（补考）`, startTime: '', endTime: '' })
  rtOpen.value = true
}
async function createRetake() {
  if (!rtf.title || !rtf.startTime || !rtf.endTime) return ElMessage.warning('请填写名称和起止时间')
  if (rtf.endTime <= rtf.startTime) return ElMessage.warning('结束时间须晚于开始时间')
  const r = await http.post(`/exams/${exam.value.id}/retake`, rtf)
  ElMessage.success(`已发起补考，考生 ${r.candidates} 人`)
  rtOpen.value = false
  await load()
}
async function publish() { await http.post('/exams', pub); ElMessage.success('已发布'); pubOpen.value = false; await load() }
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 12px; }
.hd { display: flex; justify-content: space-between; align-items: center; }
.ml { margin-left: 8px; }
.rt-tip { margin-bottom: 10px; }
.rt-old { font-size: 12px; color: #909399; margin-top: 8px; }
.rt-form { margin-top: 12px; }
.rq { border-bottom: 1px dashed #e4e7ed; padding: 10px 0; }
.stem { font-weight: 600; }
.ans { margin: 6px 0; font-size: 13px; background: #f8f8f8; padding: 6px; }
.pts { margin: 6px 0; }
.ops { display: flex; gap: 8px; align-items: center; }
</style>
