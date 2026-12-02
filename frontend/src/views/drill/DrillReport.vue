<template>
  <div v-if="r" class="report">
    <el-card shadow="never">
      <div class="top">
        <div>
          <div class="title">{{ r.scriptName }} · 评分报告</div>
          <div class="sub">{{ r.student }} · {{ r.dept }} · {{ r.post }}　{{ r.startAt }} 至 {{ r.endAt }}　共 {{ r.turns }} 轮
            <el-tag size="small" :type="r.purpose === 'ASSESS' ? 'danger' : 'primary'">{{ r.purpose === 'ASSESS' ? `考核（第 ${r.attemptNo} 次）` : '练习' }}</el-tag>
          </div>
        </div>
        <div class="score">
          <div :class="['total', r.passed === null ? 'wait' : r.passed ? 'ok' : 'bad']">{{ r.finalScore ?? '待评' }}</div>
          <div class="pass">及格线 {{ r.passScore }} · <b :class="r.passed ? 'ok' : 'bad'">{{ r.passed === null ? 'AI 沟通分待补' : r.passed ? '合格' : '不合格' }}</b></div>
        </div>
      </div>
    </el-card>

    <div class="grid">
      <el-card shadow="never">
        <template #header>四维得分</template>
        <EChart :option="radar" height="300px" />
        <div class="formula">规则分 {{ r.ruleScore }}（满分 75）+ AI 沟通分 {{ r.aiScore ?? '待补' }}（满分 25）− 额外扣分 {{ r.extraDeduction }} = <b>{{ r.finalScore ?? '待评' }}</b></div>
      </el-card>
      <el-card shadow="never">
        <template #header>评分说明</template>
        <el-descriptions :column="1" size="small" border>
          <el-descriptions-item v-for="d in r.dimensions" :key="d.code" :label="DIM[d.code]">
            <el-progress :percentage="d.score * 4" :format="() => `${d.score} / 25`" :color="d.score >= 20 ? '#67c23a' : '#e6a23c'" />
          </el-descriptions-item>
        </el-descriptions>
        <el-alert class="note" type="info" :closable="false" show-icon
          title="安全确认、上报流程、处置时效由规则判定；沟通用语由 AI 评分官给出，考核成绩须教员确认后生效。" />
      </el-card>
    </div>

    <el-card shadow="never">
      <template #header>扣分明细（附预案条款）</template>
      <el-table :data="r.deductions" size="small" border>
        <el-table-column prop="no" label="#" width="44" />
        <el-table-column label="来源" width="70"><template #default="{ row }"><el-tag size="small" :type="row.source === 'RULE' ? '' : 'warning'">{{ row.source === 'RULE' ? '规则' : 'AI' }}</el-tag></template></el-table-column>
        <el-table-column label="维度" width="96"><template #default="{ row }">{{ row.dimension ? DIM[row.dimension] : '额外扣分' }}</template></el-table-column>
        <el-table-column prop="points" label="扣分" width="60" />
        <el-table-column prop="reason" label="原因" min-width="220" />
        <el-table-column label="学员原话" min-width="150"><template #default="{ row }">{{ row.evidence || '—' }}</template></el-table-column>
        <el-table-column label="条款" min-width="230">
          <template #default="{ row }"><b>{{ row.clauseCode }}</b> {{ CLAUSES[row.clauseCode] }}</template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card shadow="never">
      <template #header>对话回放</template>
      <el-collapse>
        <el-collapse-item v-for="n in r.replay" :key="n.seq" :title="`第 ${n.seq} 节点 · ${n.title}`">
          <div v-for="(l, i) in n.lines" :key="i" class="line"><b>{{ WHO[l[0]] }}：</b>{{ l[1] }}</div>
        </el-collapse-item>
      </el-collapse>
    </el-card>

    <div v-if="canConfirm && r.status === 'SCORED'" class="actions">
      <el-button @click="adjust = true">{{ r.aiScoreStatus === 'PENDING' ? '给出沟通分并确认' : '改分' }}</el-button>
      <el-button type="primary" :disabled="r.aiScoreStatus === 'PENDING'" @click="confirm()">确认成绩</el-button>
    </div>
    <el-dialog v-model="adjust" title="改分" width="420px">
      <el-form label-width="70px">
        <el-form-item label="沟通分"><el-input-number v-model="newScore" :min="0" :max="25" :step="0.5" /><span class="muted">（满分 25）</span></el-form-item>
        <el-form-item label="理由"><el-input v-model="reason" type="textarea" :placeholder="r.aiScoreStatus === 'PENDING' ? '选填' : '必填，改分留痕'" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="adjust = false">取消</el-button><el-button type="primary" :disabled="r.aiScoreStatus !== 'PENDING' && !reason" @click="confirm(newScore)">保存并确认</el-button></template>
    </el-dialog>
  </div>
  <el-empty v-else-if="denied" description="无法查看这份评分报告：记录不存在，或不在你的查看范围内" />
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import EChart from '@/components/EChart.vue'
import { getReport, confirmDrill, USE_MOCK_M1 } from '@/api/drill'
import { useUserStore } from '@/stores/user'

const DIM = { SAFETY: '安全确认', REPORT: '上报流程', TIMELINESS: '处置时效', COMMUNICATION: '沟通用语' }
const WHO = { PASSENGER: '乘客', DISPATCHER: '行调', STUDENT: '学员' }
// 《车站应急处置预案（教学模拟）》条款摘要（演示用）
const CLAUSES = {
  'YA01-2.1': '处置遵循“先人后物、先控制后处理”原则。',
  'YA01-2.2': '对乘客使用礼貌用语，语气平稳，先安抚后说明。',
  'YA01-3.1': '发现夹人夹物，立即按压站台紧急停车按钮。',
  'YA01-3.2': '向行调报告站名、上下行、门号和现场情况。',
  'YA01-3.3': '确认人员是否受伤及物品夹住位置。',
  'YA01-3.4': '未经行调同意不得取消紧急停车。',
  'YA01-3.5': '处置期间进行客运广播，安抚站台乘客。',
  'YA01-3.7': '不得向乘客承诺具体恢复运行时间。'
}
const route = useRoute()
const store = useUserStore()
const r = ref(null)
const adjust = ref(false)
const newScore = ref(20)
const reason = ref('')
const canConfirm = computed(() => store.role === 'INSTRUCTOR')

const radar = computed(() => ({
  tooltip: {},
  radar: { indicator: r.value.dimensions.map((d) => ({ name: DIM[d.code], max: 25 })), radius: '65%' },
  series: [{ type: 'radar', data: [{ value: r.value.dimensions.map((d) => d.score), name: '得分', areaStyle: { opacity: 0.25 } }] }]
}))

const denied = ref(false)
const load = async () => { try { r.value = await getReport(route.params.recordId) } catch (e) { denied.value = !r.value; throw e } }
// 评分官在后台异步给沟通分：结束演练后记录先置为 SCORED、AI 评分状态为 PENDING，
// 页面每 2 秒刷新一次，直到评分官给出结果；最多等 60 秒，仍未给出则保持“待补”，由教员补评
let poll, tries = 0
const scoring = () => r.value && (r.value.status === 'SCORING' || r.value.aiScoreStatus === 'PENDING')
onMounted(async () => {
  await load()
  poll = setInterval(async () => {
    if (!scoring() || ++tries > 30) return clearInterval(poll)
    await load()
  }, 2000)
})
onBeforeUnmount(() => clearInterval(poll))
async function confirm(aiScore) {
  if (!USE_MOCK_M1) await confirmDrill(route.params.recordId, { aiScore, reason: reason.value || undefined })
  adjust.value = false
  ElMessage.success(r.value.purpose === 'ASSESS' ? '成绩已确认，将计入资格评定' : '沟通分已给出')
  await load()
}
</script>

<style scoped>
.report { display: flex; flex-direction: column; gap: 12px; }
.top { display: flex; justify-content: space-between; align-items: center; }
.title { font-size: 18px; font-weight: 600; }
.sub { color: #606266; font-size: 13px; margin-top: 6px; }
.score { text-align: right; }
.total { font-size: 40px; font-weight: 700; line-height: 1; }
.pass { font-size: 13px; color: #606266; margin-top: 4px; }
.ok { color: #67c23a; }
.bad { color: #f56c6c; }
.wait { color: #e6a23c; font-size: 28px; }
.muted { color: #909399; font-size: 12px; margin-left: 8px; }
.grid { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
.formula { text-align: center; color: #606266; font-size: 13px; }
.note { margin-top: 12px; }
.line { line-height: 1.9; font-size: 13px; }
.actions { text-align: right; }
@media (max-width: 900px) { .grid { grid-template-columns: 1fr; } }
</style>
