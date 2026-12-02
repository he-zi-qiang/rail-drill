<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">规章问答统计</h2>
        <div class="page-desc">统计区间 {{ data?.from }} ~ {{ data?.to }}；相关度低于 {{ data?.refuseThreshold }} 视为未检索到依据并拒答。未命中问题可用于补充知识库。</div>
      </div>
      <div class="flex">
        <el-radio-group v-model="days" size="small" @change="load">
          <el-radio-button :value="7">近 7 天</el-radio-button>
          <el-radio-button :value="14">近 14 天</el-radio-button>
          <el-radio-button :value="30">近 30 天</el-radio-button>
          <el-radio-button :value="90">近 90 天</el-radio-button>
        </el-radio-group>
        <el-button size="small" :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <template v-if="data">
      <el-row :gutter="14">
        <el-col v-for="c in cards" :key="c.label" :xs="12" :sm="8" :md="4">
          <div class="stat card">
            <div class="stat-label">{{ c.label }}</div>
            <div class="stat-value" :style="{ color: c.color }">{{ c.value }}<span class="stat-unit">{{ c.unit }}</span></div>
            <div class="stat-sub">{{ c.sub }}</div>
          </div>
        </el-col>
      </el-row>

      <el-row :gutter="14">
        <el-col :xs="24" :md="16">
          <div class="card box">
            <div class="card-title"><span>每日提问与命中率</span><span class="sub">柱：提问数；线：命中率（%）</span></div>
            <EChart :option="trendOption" height="280px" />
          </div>
        </el-col>
        <el-col :xs="24" :md="8">
          <div class="card box">
            <div class="card-title"><span>回答方式占比</span><span class="sub">共 {{ s.total }} 次</span></div>
            <el-empty v-if="!s.total" description="暂无提问" :image-size="80" />
            <EChart v-else :option="modeOption" height="280px" />
          </div>
        </el-col>
      </el-row>

      <el-row :gutter="14">
        <el-col :xs="24" :md="12">
          <div class="card box">
            <div class="card-title"><span>被引用最多的条款 Top10</span><span class="sub">按作为首要依据次数排序</span></div>
            <el-table :data="data.topClauses" size="small" border empty-text="暂无数据">
              <el-table-column type="index" label="#" width="44" />
              <el-table-column label="条款" width="100"><template #default="{ row }"><span class="clause-code">{{ row.clauseCode }}</span></template></el-table-column>
              <el-table-column prop="content" label="内容" min-width="200" show-overflow-tooltip />
              <el-table-column prop="topCount" label="首要依据" width="80" align="center" />
              <el-table-column prop="citeCount" label="被引用" width="70" align="center" />
            </el-table>
          </div>
        </el-col>
        <el-col :xs="24" :md="12">
          <div class="card box">
            <div class="card-title"><span>未命中问题 Top20</span><span class="sub">未检索到依据或被拒答，建议补充知识库</span></div>
            <el-table :data="data.missedQuestions" size="small" border empty-text="暂无未命中问题">
              <el-table-column type="index" label="#" width="44" />
              <el-table-column prop="question" label="问题" min-width="200" show-overflow-tooltip />
              <el-table-column prop="count" label="次数" width="60" align="center" />
              <el-table-column label="最高相关度" width="90" align="center"><template #default="{ row }">{{ row.topScore == null ? '—' : row.topScore.toFixed(2) }}</template></el-table-column>
              <el-table-column prop="lastTime" label="最近提问" width="150" />
            </el-table>
          </div>
        </el-col>
      </el-row>
    </template>
    <el-skeleton v-else :rows="8" animated />
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import http from '@/api/http'
import EChart from '@/components/EChart.vue'

const days = ref(30); const data = ref(null); const loading = ref(false)
const s = computed(() => data.value?.summary || {})

async function load() {
  loading.value = true
  try { data.value = await http.get('/stats/kb', { params: { days: days.value } }) } finally { loading.value = false }
}
onMounted(load)

const cards = computed(() => [
  { label: '总提问数', value: s.value.total, unit: '次', sub: `平均响应 ${s.value.avgCostMs} ms`, color: '#1f5fbf' },
  { label: '命中率', value: s.value.hitRate, unit: '%', sub: `检索到依据 ${s.value.hitCount} 次`, color: '#16a34a' },
  { label: '拒答率', value: s.value.refuseRate, unit: '%', sub: `拒答 ${s.value.refusedCount} 次`, color: '#dc2626' },
  { label: 'AI 回答占比', value: s.value.aiRate, unit: '%', sub: `AI 回答 ${s.value.aiCount} 次`, color: '#7c3aed' },
  { label: '原文降级占比', value: s.value.rawRate, unit: '%', sub: `AI 不可用时展示原文 ${s.value.rawCount} 次`, color: '#d97706' },
  { label: '好评率', value: s.value.goodRate, unit: '%', sub: `有用 ${s.value.upCount} / 没用 ${s.value.downCount}（反馈率 ${s.value.feedbackRate}%）`, color: '#0891b2' }
])

const trendOption = computed(() => {
  const t = data.value?.trend || []
  return {
    animation: false,
    grid: { left: 36, right: 44, top: 30, bottom: 28 },
    tooltip: { trigger: 'axis' },
    legend: { top: 0, right: 0, itemWidth: 12, itemHeight: 8, textStyle: { fontSize: 12 } },
    xAxis: { type: 'category', data: t.map((x) => x.date.slice(5)), axisLabel: { fontSize: 11, color: '#6b7280' }, axisLine: { lineStyle: { color: '#d1d5db' } }, axisTick: { show: false } },
    yAxis: [
      { type: 'value', minInterval: 1, axisLabel: { fontSize: 11, color: '#9ca3af' }, splitLine: { lineStyle: { color: '#eef0f4' } } },
      { type: 'value', min: 0, max: 100, axisLabel: { fontSize: 11, color: '#9ca3af', formatter: '{value}%' }, splitLine: { show: false } }
    ],
    series: [
      { name: '命中', type: 'bar', stack: 'q', data: t.map((x) => x.hit), barMaxWidth: 22, itemStyle: { color: '#1f5fbf' } },
      { name: '未命中', type: 'bar', stack: 'q', data: t.map((x) => x.total - x.hit), barMaxWidth: 22, itemStyle: { color: '#f59e0b', borderRadius: [4, 4, 0, 0] } },
      { name: '命中率', type: 'line', yAxisIndex: 1, smooth: true, symbolSize: 6, connectNulls: true, data: t.map((x) => (x.total ? x.hitRate : null)), itemStyle: { color: '#16a34a' } }
    ]
  }
})

const modeOption = computed(() => ({
  animation: false,
  tooltip: { trigger: 'item', formatter: '{b}：{c} 次（{d}%）' },
  legend: { bottom: 0, itemWidth: 12, itemHeight: 8, textStyle: { fontSize: 12 } },
  series: [{
    type: 'pie', radius: ['42%', '68%'], center: ['50%', '45%'], label: { formatter: '{d}%', fontSize: 11 },
    data: [
      { name: 'AI 回答', value: s.value.aiCount, itemStyle: { color: '#7c3aed' } },
      { name: '原文降级', value: s.value.rawCount, itemStyle: { color: '#d97706' } },
      { name: '拒答', value: s.value.refuseModeCount, itemStyle: { color: '#9ca3af' } }
    ]
  }]
}))
</script>

<style scoped>
.stat { margin-bottom: 14px; padding: 14px 16px; }
.stat-label { color: var(--rd-text-2); font-size: 13px; }
.stat-value { font-size: 26px; font-weight: 700; line-height: 36px; }
.stat-unit { font-size: 13px; font-weight: 400; color: var(--rd-text-3); margin-left: 4px; }
.stat-sub { font-size: 12px; color: var(--rd-text-3); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.box { margin-bottom: 14px; }
</style>
