<template>
  <div class="page" v-if="data">
    <div class="page-head">
      <div>
        <h2 class="page-title">{{ greeting }}，{{ store.user?.realName }}</h2>
        <div class="page-desc">今天是 {{ todayText }}，以下为{{ store.roleLabel }}工作台。</div>
      </div>
      <el-tag type="warning" effect="plain">教学模拟数据</el-tag>
    </div>

    <el-row :gutter="14">
      <el-col v-for="c in data.cards" :key="c.label" :xs="12" :sm="12" :md="6">
        <div class="stat card">
          <div class="stat-icon" :style="{ background: c.color + '14', color: c.color }">
            <el-icon :size="22"><component :is="c.icon" /></el-icon>
          </div>
          <div class="stat-body">
            <div class="stat-label">{{ c.label }}</div>
            <div class="stat-value">{{ c.value }}<span class="stat-unit">{{ c.unit }}</span></div>
            <div class="stat-sub">{{ c.sub }}</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="14" class="row2">
      <el-col :xs="24" :md="14">
        <div class="card todo-card">
          <div class="card-title">
            <span>待办事项</span>
            <span class="sub">共 {{ data.todos.length }} 项</span>
          </div>
          <div v-for="(t, i) in data.todos" :key="i" class="todo">
            <el-tag :type="t.level" size="small" effect="light" class="todo-type">{{ t.type }}</el-tag>
            <div class="grow">
              <div class="todo-title">{{ t.title }}</div>
              <div class="todo-desc">{{ t.desc }}</div>
            </div>
            <el-button size="small" :type="i === 0 ? 'primary' : 'default'" @click="router.push(t.to)">{{ t.action }}</el-button>
          </div>
        </div>
      </el-col>
      <el-col :xs="24" :md="10">
        <div class="card">
          <div class="card-title"><span>{{ data.trend.title }}</span></div>
          <EChart :option="chartOption" height="236px" />
        </div>
        <div class="card notice">
          <div class="card-title"><span>提示</span></div>
          <ul>
            <li v-for="(n, i) in data.notices" :key="i">{{ n }}</li>
          </ul>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getDashboard } from '@/api/dashboard'
import EChart from '@/components/EChart.vue'

const store = useUserStore()
const router = useRouter()
const data = ref(null)
const greeting = (() => { const h = new Date().getHours(); return h < 6 ? '晚上好' : h < 12 ? '上午好' : h < 18 ? '下午好' : '晚上好' })()

// 当前日期与教学周（2026 秋季学期第 1 周从 8 月 24 日开始）
const todayText = (() => {
  const d = new Date()
  const week = Math.floor((d - new Date(2026, 7, 24)) / 604800000) + 1
  return `${d.getFullYear()} 年 ${d.getMonth() + 1} 月 ${d.getDate()} 日` + (week >= 1 && week <= 20 ? `（第 ${week} 周）` : '')
})()
onMounted(async () => {
  data.value = await getDashboard(store.role)
})

const palette = ['#1f5fbf', '#f59e0b', '#16a34a', '#dc2626']

const chartOption = computed(() => {
  const t = data.value.trend
  const series = t.series.map((s, i) => ({
    name: s.name,
    type: t.bar ? 'bar' : 'line',
    data: s.data,
    smooth: true,
    barMaxWidth: 26,
    symbolSize: 7,
    itemStyle: { color: palette[i], borderRadius: t.bar ? [4, 4, 0, 0] : 0 },
    areaStyle: t.bar ? undefined : { color: 'rgba(31,95,191,0.08)' },
    markLine: t.markLine && i === 0
      ? { symbol: 'none', silent: true, lineStyle: { color: '#dc2626', type: 'dashed' }, label: { formatter: '及格线 ' + t.markLine, color: '#dc2626', fontSize: 11 }, data: [{ yAxis: t.markLine }] }
      : undefined
  }))
  return {
    animation: false,
    grid: { left: 36, right: 16, top: t.series.length > 1 ? 30 : 16, bottom: 28 },
    tooltip: { trigger: 'axis' },
    legend: t.series.length > 1 ? { top: 0, right: 0, itemWidth: 12, itemHeight: 8, textStyle: { fontSize: 12 } } : undefined,
    xAxis: { type: 'category', data: t.x, axisLabel: { fontSize: 11, color: '#6b7280', interval: 0, rotate: t.x.length > 6 ? 20 : 0 }, axisLine: { lineStyle: { color: '#d1d5db' } }, axisTick: { show: false } },
    yAxis: { type: 'value', axisLabel: { fontSize: 11, color: '#9ca3af' }, splitLine: { lineStyle: { color: '#eef0f4' } } },
    series
  }
})
</script>

<style scoped>
.stat {
  display: flex;
  gap: 14px;
  align-items: flex-start;
  margin-bottom: 14px;
}
.stat-icon {
  width: 46px;
  height: 46px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.stat-label {
  color: var(--rd-text-2);
  font-size: 13px;
}
.stat-value {
  font-size: 26px;
  font-weight: 700;
  line-height: 36px;
}
.stat-unit {
  font-size: 13px;
  font-weight: 400;
  color: var(--rd-text-3);
  margin-left: 4px;
}
.stat-sub {
  font-size: 12px;
  color: var(--rd-text-3);
}
.row2 {
  margin-top: 0;
}
.todo-card {
  min-height: 100%;
}
.todo {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 13px 4px;
  border-bottom: 1px dashed var(--rd-border);
}
.todo:last-child {
  border-bottom: none;
}
.todo-type {
  width: 68px;
  justify-content: center;
  flex-shrink: 0;
}
.todo-title {
  font-weight: 600;
  font-size: 14px;
  margin-bottom: 4px;
}
.todo-desc {
  font-size: 12.5px;
  color: var(--rd-text-3);
}
.notice ul {
  margin: 0;
  padding-left: 18px;
  color: var(--rd-text-2);
  font-size: 13px;
  line-height: 1.9;
}
.card + .card {
  margin-top: 14px;
}
</style>
