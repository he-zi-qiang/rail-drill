<template>
  <div class="page">
    <el-card shadow="never">
      <div class="bar">
        <span class="lbl">考试</span>
        <el-select v-model="examId" placeholder="选择考试" filterable class="sel" @change="load">
          <el-option v-for="e in exams" :key="e.id" :label="`${e.title}（${e.startTime?.slice(0, 10)}）`" :value="e.id">
            <span>{{ e.title }}</span>
            <span class="opt-sub">{{ e.parentExamId ? '补考 · ' : '' }}应考 {{ e.expected }} / 实考 {{ e.actual }}</span>
          </el-option>
        </el-select>
        <el-tag v-if="data" size="small" :type="data.scorePublished ? 'success' : 'warning'">{{ data.scorePublished ? '成绩已发布' : '成绩未发布' }}</el-tag>
        <el-tag v-if="data?.parentExamId" size="small" type="info">补考（原考试 ID {{ data.parentExamId }}）</el-tag>
        <el-tag v-if="data?.deptScoped" size="small" type="info">仅统计本部门考生</el-tag>
      </div>
      <div v-if="data" class="meta">试卷：{{ data.paperTitle }}（满分 {{ data.paperTotal }}，及格线 {{ data.passScore }}） · 时间：{{ data.startTime }} 至 {{ data.endTime }}</div>
    </el-card>

    <template v-if="data">
      <el-row :gutter="12">
        <el-col v-for="c in cards" :key="c.label" :xs="12" :sm="8" :md="4">
          <div class="stat">
            <div class="stat-label">{{ c.label }}</div>
            <div class="stat-value" :style="{ color: c.color }">{{ c.value ?? '—' }}<span class="unit">{{ c.value == null ? '' : c.unit }}</span></div>
            <div class="stat-sub">{{ c.sub }}</div>
          </div>
        </el-col>
      </el-row>

      <el-row :gutter="12">
        <el-col :xs="24" :md="10">
          <el-card shadow="never">
            <template #header>分数段分布</template>
            <EChart :option="distOption" height="260px" />
          </el-card>
        </el-col>
        <el-col :xs="24" :md="14">
          <el-card shadow="never">
            <template #header>按车站（部门）汇总</template>
            <el-table :data="data.depts" size="small" border>
              <el-table-column prop="dept" label="部门" min-width="120" />
              <el-table-column prop="expected" label="应考" width="60" />
              <el-table-column prop="actual" label="实考" width="60" />
              <el-table-column prop="absent" label="缺考" width="60" />
              <el-table-column prop="passed" label="及格" width="60" />
              <el-table-column label="及格率" width="80"><template #default="{ row }">{{ row.passRate }}%</template></el-table-column>
              <el-table-column label="平均分" width="70"><template #default="{ row }">{{ row.avg ?? '—' }}</template></el-table-column>
              <el-table-column label="最高/最低" width="90"><template #default="{ row }">{{ row.max ?? '—' }} / {{ row.min ?? '—' }}</template></el-table-column>
            </el-table>
          </el-card>
        </el-col>
      </el-row>

      <el-card shadow="never">
        <template #header>
          <div class="hd"><span>每题正确率</span><span class="tip">客观题按判分统计正确率；简答题按平均得分 / 分值统计得分率</span></div>
        </template>
        <el-empty v-if="!data.questions.some((q) => q.answered > 0)" description="暂无答题明细（演示数据只有总分时不统计每题正确率）" :image-size="60" />
        <el-table v-else :data="data.questions" size="small" border>
          <el-table-column prop="sortNo" label="题号" width="55" />
          <el-table-column label="题型" width="70"><template #default="{ row }"><el-tag size="small" :type="Q_TYPES[row.qType]?.tag">{{ Q_TYPES[row.qType]?.label || row.qType }}</el-tag></template></el-table-column>
          <el-table-column prop="stem" label="题干" min-width="260" show-overflow-tooltip />
          <el-table-column prop="score" label="分值" width="60" />
          <el-table-column prop="answered" label="作答" width="60" />
          <el-table-column label="答对 / 均分" width="90"><template #default="{ row }">{{ row.qType === 'SHORT' ? (row.avgScore ?? '—') : row.correct }}</template></el-table-column>
          <el-table-column label="正确率 / 得分率" min-width="170">
            <template #default="{ row }">
              <template v-if="row.rate != null">
                <el-progress :percentage="row.rate" :status="row.rate < 60 ? 'exception' : row.rate >= 85 ? 'success' : ''" :stroke-width="10" />
              </template>
              <span v-else class="tip">—</span>
            </template>
          </el-table-column>
        </el-table>
      </el-card>

      <el-card shadow="never">
        <template #header>考生成绩</template>
        <el-table :data="data.students" size="small" border max-height="360">
          <el-table-column prop="name" label="学员" width="90" />
          <el-table-column prop="dept" label="部门" width="120" />
          <el-table-column label="状态" width="100"><template #default="{ row }">{{ REC[row.status] || row.status }}</template></el-table-column>
          <el-table-column label="总分" width="80"><template #default="{ row }">{{ row.totalScore ?? '—' }}</template></el-table-column>
          <el-table-column label="结果" width="90">
            <template #default="{ row }">
              <el-tag v-if="row.passed === 1 || row.passed === true" size="small" type="success">及格</el-tag>
              <el-tag v-else-if="row.totalScore != null" size="small" type="danger">不及格</el-tag>
              <el-tag v-else size="small" type="info">{{ ['NOT_STARTED', 'ANSWERING'].includes(row.status) ? '缺考' : '待出分' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="已发布" width="70"><template #default="{ row }">{{ row.published ? '是' : '否' }}</template></el-table-column>
        </el-table>
      </el-card>
    </template>
    <el-empty v-else-if="!exams.length" description="暂无考试" />
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import http from '@/api/http'
import EChart from '@/components/EChart.vue'
import { Q_TYPES } from '@/utils/dict'

const REC = { NOT_STARTED: '未参加', ANSWERING: '作答中', SUBMITTED: '已交卷', REVIEWING: '待复核', GRADED: '已判分' }
const exams = ref([])
const examId = ref(null)
const data = ref(null)

const cards = computed(() => {
  const s = data.value.summary
  return [
    { label: '应考 / 实考', value: `${s.expected} / ${s.actual}`, unit: '人', sub: `缺考 ${s.absent} 人`, color: '#1f5fbf' },
    { label: '及格人数', value: s.passed, unit: '人', sub: `已出分 ${s.scored} 人`, color: '#16a34a' },
    { label: '及格率', value: s.passRate, unit: '%', sub: '及格 / 实考', color: s.passRate < 60 ? '#dc2626' : '#16a34a' },
    { label: '平均分', value: s.avg, unit: '分', sub: '已出分考生', color: '#d97706' },
    { label: '最高分', value: s.max, unit: '分', sub: '', color: '#7c3aed' },
    { label: '最低分', value: s.min, unit: '分', sub: '', color: '#64748b' }
  ]
})

const distOption = computed(() => {
  const d = data.value?.distribution || []
  return {
    tooltip: { trigger: 'axis' },
    grid: { left: 36, right: 12, top: 20, bottom: 28 },
    xAxis: { type: 'category', data: d.map((x) => x.range) },
    yAxis: { type: 'value', minInterval: 1, name: '人数' },
    series: [{
      type: 'bar', barWidth: '50%', name: '人数',
      data: d.map((x, i) => ({ value: x.count, itemStyle: { color: i === 0 ? '#dc2626' : '#1f5fbf' } })),
      label: { show: true, position: 'top' }
    }]
  }
})

async function load() {
  if (!examId.value) return
  data.value = await http.get(`/stats/exams/${examId.value}`)
}

onMounted(async () => {
  exams.value = await http.get('/stats/exams')
  // 默认选第一场已有考生成绩的考试
  const first = exams.value.find((e) => e.actual > 0) || exams.value[0]
  if (first) { examId.value = first.id; await load() }
})
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 12px; }
.bar { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
.lbl { font-size: 13px; color: #606266; }
.sel { width: 360px; max-width: 100%; }
.opt-sub { float: right; color: #909399; font-size: 12px; margin-left: 12px; }
.meta { margin-top: 8px; font-size: 12px; color: #909399; }
.hd { display: flex; justify-content: space-between; align-items: center; }
.tip { font-size: 12px; color: #909399; }
.stat { background: #fff; border: 1px solid #ebeef5; border-radius: 6px; padding: 12px 14px; margin-bottom: 12px; }
.stat-label { font-size: 12px; color: #909399; }
.stat-value { font-size: 22px; font-weight: 600; margin: 4px 0; }
.unit { font-size: 12px; margin-left: 2px; color: #909399; font-weight: 400; }
.stat-sub { font-size: 12px; color: #c0c4cc; min-height: 16px; }
</style>
