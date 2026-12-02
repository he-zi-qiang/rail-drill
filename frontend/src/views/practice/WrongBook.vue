<template>
  <el-card shadow="never">
    <template #header>
      <div class="hd">
        <span>错题本 <span class="muted">（练习答错与已发布成绩考试中答错的客观题自动汇入）</span></span>
        <div>
          <el-button size="small" :loading="syncing" @click="sync">同步考试错题</el-button>
          <el-button size="small" type="primary" :disabled="!pendingCount" @click="redoAll">重练全部错题（{{ pendingCount }}）</el-button>
        </div>
      </div>
    </template>
    <div class="filters">
      <el-select v-model="filter.kpId" clearable placeholder="全部知识点" style="width: 200px" @change="load">
        <el-option v-for="k in kps" :key="k.id" :value="k.id" :label="(k.parentId ? '　' : '') + k.name" />
      </el-select>
      <el-radio-group v-model="filter.mastered" @change="load">
        <el-radio-button value="">全部</el-radio-button>
        <el-radio-button :value="0">待巩固</el-radio-button>
        <el-radio-button :value="1">已掌握</el-radio-button>
      </el-radio-group>
    </div>
    <el-table :data="rows" size="small" border v-loading="loading" empty-text="暂无错题，继续保持">
      <el-table-column type="expand">
        <template #default="{ row }">
          <div class="detail">
            <div v-for="o in row.options" :key="o.key" :class="optClass(row, o.key)">{{ o.key }}. {{ o.text }}</div>
            <div><b>我的错误答案：</b><span class="bad">{{ fmt(row.myAnswer) || '未作答' }}</span>　<b>正确答案：</b><span class="ok">{{ fmt(row.rightAnswer) }}</span></div>
            <div v-if="row.analysis"><b>解析：</b>{{ row.analysis }}</div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="题型" width="70"><template #default="{ row }"><el-tag size="small" :type="Q_TYPES[row.qType]?.tag">{{ Q_TYPES[row.qType]?.label }}</el-tag></template></el-table-column>
      <el-table-column prop="stem" label="题干" min-width="260" show-overflow-tooltip />
      <el-table-column prop="kpName" label="知识点" width="130" show-overflow-tooltip />
      <el-table-column label="我的答案 / 正确答案" width="140"><template #default="{ row }"><span class="bad">{{ fmt(row.myAnswer) || '—' }}</span> / <span class="ok">{{ fmt(row.rightAnswer) }}</span></template></el-table-column>
      <el-table-column prop="wrongCount" label="错误次数" width="80" />
      <el-table-column label="来源" width="70"><template #default="{ row }">{{ row.source === 'EXAM' ? '考试' : '练习' }}</template></el-table-column>
      <el-table-column prop="lastWrongTime" label="最近答错" width="150" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }"><el-tag size="small" :type="row.mastered ? 'success' : 'warning'">{{ row.mastered ? '已掌握' : `待巩固 ${row.rightStreak}/2` }}</el-tag></template>
      </el-table-column>
      <el-table-column label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openRedo(row)">重做</el-button>
          <el-button link :type="row.mastered ? 'warning' : 'success'" @click="toggle(row)">{{ row.mastered ? '取消掌握' : '标记掌握' }}</el-button>
          <el-button link type="danger" @click="remove(row)">移出</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="redoOpen" title="重做错题" width="600px">
      <template v-if="cur">
        <div class="stem"><el-tag size="small" :type="Q_TYPES[cur.qType]?.tag">{{ Q_TYPES[cur.qType]?.label }}</el-tag> {{ cur.stem }}</div>
        <el-radio-group v-if="cur.qType === 'SINGLE'" v-model="answer" :disabled="!!fb" class="col">
          <el-radio v-for="o in cur.options" :key="o.key" :value="o.key">{{ o.key }}. {{ o.text }}</el-radio>
        </el-radio-group>
        <el-checkbox-group v-else-if="cur.qType === 'MULTI'" v-model="multi" :disabled="!!fb" class="col">
          <el-checkbox v-for="o in cur.options" :key="o.key" :value="o.key">{{ o.key }}. {{ o.text }}</el-checkbox>
        </el-checkbox-group>
        <el-radio-group v-else-if="cur.qType === 'JUDGE'" v-model="answer" :disabled="!!fb">
          <el-radio value="T">正确</el-radio><el-radio value="F">错误</el-radio>
        </el-radio-group>
        <el-input v-else v-model="answer" type="textarea" :rows="4" :disabled="!!fb" />
        <el-alert v-if="fb" class="mt" :closable="false" show-icon :type="fb.correct === false ? 'error' : 'success'"
                  :title="fb.correct === false ? `回答错误，正确答案 ${fmt(fb.rightAnswer)}` : fb.correct ? '回答正确' : '已提交，请对照参考要点'">
          <div v-if="fb.analysis">解析：{{ fb.analysis }}</div>
          <div v-for="b in fb.basis" :key="b.clauseCode">依据 {{ b.clauseCode }}：{{ b.content }}</div>
          <div v-if="fb.wrongBook">{{ fb.wrongBook.mastered ? '已连续答对，自动标记为已掌握' : `连续答对 ${fb.wrongBook.rightStreak}/${fb.wrongBook.masterStreak} 次` }}</div>
        </el-alert>
      </template>
      <template #footer>
        <el-button @click="redoOpen = false">关闭</el-button>
        <el-button v-if="!fb" type="primary" :loading="submitting" @click="submitRedo">提交</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getWrongBook, getPracticeKps, syncWrongBook, setWrongMastered, removeWrong, submitPracticeAnswer } from '@/api/practice'
import { Q_TYPES } from '@/utils/dict'

const router = useRouter()
const rows = ref([])
const kps = ref([])
const loading = ref(false)
const syncing = ref(false)
const filter = reactive({ kpId: null, mastered: 0 })
const pendingCount = computed(() => rows.value.filter((r) => !r.mastered).length)
const fmt = (a) => (a === 'T' ? '正确' : a === 'F' ? '错误' : a || '')

function optClass(row, key) {
  const right = (row.rightAnswer || '').split(',')
  const mine = (row.myAnswer || '').split(',')
  return ['opt', right.includes(key) ? 'ok' : mine.includes(key) ? 'bad' : '']
}

async function load() {
  loading.value = true
  try {
    const params = {}
    if (filter.kpId) params.kpId = filter.kpId
    if (filter.mastered !== '') params.mastered = filter.mastered
    rows.value = await getWrongBook(params)
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  kps.value = await getPracticeKps()
  await load()
})

async function sync() {
  syncing.value = true
  try {
    const r = await syncWrongBook()
    ElMessage.success(`同步完成：新增 ${r.added} 题，更新 ${r.updated} 题`)
    await load()
  } finally {
    syncing.value = false
  }
}

function redoAll() {
  router.push({ path: '/practice/drill-questions', query: { mode: 'WRONG', ...(filter.kpId ? { kpId: filter.kpId } : {}) } })
}

async function toggle(row) {
  await setWrongMastered(row.id, !row.mastered)
  ElMessage.success(row.mastered ? '已改为待巩固' : '已标记为掌握')
  await load()
}

async function remove(row) {
  await ElMessageBox.confirm('移出后不再显示；之后再答错或考试中再次答错会重新加入。确定移出？', '移出错题本', { type: 'warning' })
  await removeWrong(row.id)
  ElMessage.success('已移出')
  await load()
}

// 单题重做
const redoOpen = ref(false)
const cur = ref(null)
const answer = ref('')
const multi = ref([])
const fb = ref(null)
const submitting = ref(false)
function openRedo(row) {
  cur.value = row
  answer.value = ''
  multi.value = []
  fb.value = null
  redoOpen.value = true
}
async function submitRedo() {
  const a = cur.value.qType === 'MULTI' ? [...multi.value].sort().join(',') : (answer.value || '').trim()
  if (!a) return ElMessage.warning('请先作答')
  submitting.value = true
  try {
    fb.value = await submitPracticeAnswer({ questionId: cur.value.questionId, answer: a })
    await load()
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.hd { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px; }
.muted { color: #909399; font-size: 12px; font-weight: normal; }
.filters { display: flex; gap: 12px; margin-bottom: 12px; flex-wrap: wrap; }
.detail { padding: 4px 24px; line-height: 1.9; font-size: 13px; }
.opt { padding-left: 4px; }
.ok { color: #16a34a; }
.bad { color: #dc2626; }
.stem { margin-bottom: 12px; line-height: 1.6; }
.col { display: flex; flex-direction: column; align-items: flex-start; gap: 6px; }
.mt { margin-top: 12px; }
</style>
