<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="page-title">{{ isInstructor ? '剧本与演练' : '演练中心' }}</h2>
        <div class="page-desc">
          AI 扮演乘客与行车调度员陪练，状态机按预案推进剧情；练习不限次数，考核须以 AI 模式开始、每计划最多 2 次，成绩经教员确认后计入资格评定。
        </div>
      </div>
      <div class="flex">
        <el-radio-group v-model="filter" size="default">
          <el-radio-button value="ALL">全部剧本</el-radio-button>
          <el-radio-button value="ASSESS">可考核</el-radio-button>
          <el-radio-button value="PRACTICE">练习</el-radio-button>
        </el-radio-group>
        <el-button v-if="isInstructor" type="primary" :icon="Upload">导入剧本 JSON</el-button>
      </div>
    </div>

    <el-row :gutter="14">
      <el-col v-for="s in shownScripts" :key="s.id" :xs="24" :lg="12">
        <div class="card script">
          <div class="script-head">
            <div class="scene-icon" :class="s.sceneType">
              <el-icon :size="24"><component :is="s.sceneType === 'STATION_FIRE' ? 'HotWater' : 'Guide'" /></el-icon>
            </div>
            <div class="grow">
              <div class="script-name">
                {{ s.name }}
                <el-tag size="small" type="success" effect="plain">已发布 v{{ s.version }}</el-tag>
              </div>
              <div class="script-meta">
                <span class="mono">{{ s.sceneType }}</span>
                <el-divider direction="vertical" />适用岗位：{{ POSTS[s.postId] }}
                <el-divider direction="vertical" />{{ s.station }}
                <span class="sim-badge">教学模拟</span>
              </div>
            </div>
          </div>
          <p class="script-summary">{{ s.summary }}</p>
          <div class="script-facts">
            <span><el-icon><Connection /></el-icon>{{ s.nodeCount }} 个节点</span>
            <span><el-icon><UserFilled /></el-icon>{{ s.aiRoles.map((r) => AI_ROLES[r]).join('、') }}</span>
            <span><el-icon><Flag /></el-icon>及格线 {{ s.passScore }} 分</span>
            <span><el-icon><Refresh /></el-icon>总轮数上限 {{ s.maxTotalTurns }}</span>
          </div>

          <div class="purpose-row">
            <div class="purpose assess" :class="{ disabled: !s.purposes.includes('ASSESS') }">
              <div class="purpose-head">
                <el-tag type="danger" effect="dark" size="small">考核</el-tag>
                <span v-if="s.purposes.includes('ASSESS')" class="times">已用 {{ s.assessUsed }} / {{ s.assessMax }} 次</span>
              </div>
              <template v-if="s.purposes.includes('ASSESS')">
                <div class="purpose-desc">{{ s.planName }} 的考核剧本；仅 AI 模式，中途降级改记练习、不占次数。</div>
                <el-button v-if="!isInstructor" type="danger" size="small" :disabled="s.assessUsed >= s.assessMax" @click="start(s, 'ASSESS', 'AI')">
                  开始考核（第 {{ s.assessUsed + 1 }} 次）
                </el-button>
                <el-button v-else size="small" @click="router.push('/drill/records')">查看待确认成绩</el-button>
              </template>
              <div v-else class="purpose-desc">你没有正在进行的、以本剧本考核的培训计划，只能练习。</div>
            </div>
            <div class="purpose practice">
              <div class="purpose-head">
                <el-tag type="success" effect="dark" size="small">练习</el-tag>
                <span class="times">已练 {{ s.practiceCount }} 次 · 最高 {{ s.myBest ?? '-' }} 分</span>
              </div>
              <div class="purpose-desc">不限次数，成绩不进入资格评定；可选 AI 模式或剧情树模式。</div>
              <div v-if="!isInstructor" class="flex">
                <el-button type="primary" size="small" @click="start(s, 'PRACTICE', 'AI')">AI 模式练习</el-button>
                <el-button size="small" @click="start(s, 'PRACTICE', 'TREE')">剧情树练习</el-button>
              </div>
              <div v-else class="flex">
                <el-button size="small" :icon="View">预览节点</el-button>
                <el-button size="small" :icon="EditPen">修改（生成 v{{ s.version + 1 }}）</el-button>
              </div>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>

    <div class="card planned">
      <div class="card-title">
        <span>扩展场景（规划中）</span>
        <span class="sub">《城市轨道交通运营突发事件应急演练管理办法》第八条（六）所列车站服务人员演练内容，按同一剧本结构扩展</span>
      </div>
      <div class="planned-list">
        <div v-for="p in plannedScenes" :key="p" class="planned-item">
          <el-icon><Lock /></el-icon>{{ p }}<span class="muted">待建剧本</span>
        </div>
      </div>
    </div>

    <div class="card">
      <div class="card-title">
        <span>{{ isInstructor ? '近期演练记录' : '我的演练记录' }}</span>
        <span class="sub">30 分钟无操作的记录自动置为“已中止”，考核记 1 次</span>
      </div>
      <el-table :data="records" size="default">
        <el-table-column prop="id" label="记录号" width="90" />
        <el-table-column prop="scriptName" label="剧本" min-width="140" />
        <el-table-column label="用途" width="90">
          <template #default="{ row }"><el-tag :type="tagOf(DRILL_PURPOSE, row.purpose)" size="small">{{ labelOf(DRILL_PURPOSE, row.purpose) }}</el-tag></template>
        </el-table-column>
        <el-table-column label="模式" width="120">
          <template #default="{ row }"><el-tag :type="tagOf(DRILL_MODE, row.mode)" size="small" effect="plain">{{ labelOf(DRILL_MODE, row.mode) }}</el-tag></template>
        </el-table-column>
        <el-table-column label="考核次序" width="100">
          <template #default="{ row }">{{ row.attemptNo ? '第 ' + row.attemptNo + ' 次' : '—' }}</template>
        </el-table-column>
        <el-table-column prop="startAt" label="开始时间" width="170" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><el-tag :type="tagOf(DRILL_STATUS, row.status)" size="small" effect="light">{{ labelOf(DRILL_STATUS, row.status) }}</el-tag></template>
        </el-table-column>
        <el-table-column label="总分" width="90">
          <template #default="{ row }">
            <b v-if="row.finalScore !== null" :class="row.finalScore >= 80 ? 'pass' : 'fail'">{{ row.finalScore }}</b>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'RUNNING'" link type="primary" @click="router.push('/drill/run/' + row.id)">继续演练</el-button>
            <el-button v-else-if="['SCORED', 'CONFIRMED'].includes(row.status)" link type="primary" @click="router.push('/drill/report/' + row.id)">评分报告</el-button>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { Upload, View, EditPen } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { getScripts, getMyRecords, startDrill } from '@/api/drill'
import { POSTS, AI_ROLES, DRILL_PURPOSE, DRILL_MODE, DRILL_STATUS, tagOf, labelOf } from '@/utils/dict'

const router = useRouter()
const store = useUserStore()
const isInstructor = computed(() => store.role === 'INSTRUCTOR')
const filter = ref('ALL')
const scripts = ref([])
const plannedScenes = ref([])
const records = ref([])

onMounted(async () => {
  const d = await getScripts()
  scripts.value = d.scripts
  plannedScenes.value = d.plannedScenes
  records.value = await getMyRecords()
})

const shownScripts = computed(() => (filter.value === 'ALL' ? scripts.value : scripts.value.filter((s) => s.purposes.includes(filter.value))))

async function start(s, purpose, mode) {
  const isAssess = purpose === 'ASSESS'
  await ElMessageBox.confirm(
    isAssess
      ? `即将开始“${s.name}”考核（第 ${s.assessUsed + 1} 次，共 ${s.assessMax} 次）。考核只能以 AI 模式开始，中途 AI 不可用会切剧情树并改记练习；30 分钟无操作将中止并占用 1 次。`
      : `即将以${mode === 'AI' ? ' AI 模式' : '剧情树模式'}练习“${s.name}”。练习不限次数，不计入资格评定。`,
    isAssess ? '开始考核' : '开始练习',
    { confirmButtonText: '开始', cancelButtonText: '取消', type: isAssess ? 'warning' : 'info' }
  )
  const r = await startDrill({ scriptId: Number(s.id), purpose, mode, planId: isAssess ? s.planId : undefined })
  router.push('/drill/run/' + r.recordId)
}
</script>

<style scoped>
.script {
  margin-bottom: 14px;
}
.script-head {
  display: flex;
  gap: 12px;
  align-items: center;
}
.scene-icon {
  width: 46px;
  height: 46px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #e9eff9;
  color: var(--rd-primary);
  flex-shrink: 0;
}
.scene-icon.STATION_FIRE {
  background: #fdecec;
  color: #dc2626;
}
.script-name {
  font-size: 17px;
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 8px;
}
.script-meta {
  font-size: 12.5px;
  color: var(--rd-text-3);
  margin-top: 4px;
  display: flex;
  align-items: center;
  gap: 2px;
  flex-wrap: wrap;
}
.script-meta .sim-badge {
  margin-left: 8px;
}
.script-summary {
  color: var(--rd-text-2);
  font-size: 13.5px;
  line-height: 1.7;
  margin: 12px 0 10px;
}
.script-facts {
  display: flex;
  gap: 18px;
  flex-wrap: wrap;
  font-size: 12.5px;
  color: var(--rd-text-2);
  margin-bottom: 12px;
}
.script-facts span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.purpose-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}
.purpose {
  border-radius: 8px;
  padding: 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  align-items: flex-start;
}
.purpose.assess {
  background: #fff5f5;
  border: 1px solid #fde2e2;
}
.purpose.assess.disabled {
  background: #f7f8fa;
  border-color: var(--rd-border);
}
.purpose.practice {
  background: #f3faf5;
  border: 1px solid #d6f0dd;
}
.purpose-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
}
.times {
  font-size: 12px;
  color: var(--rd-text-2);
}
.purpose-desc {
  font-size: 12.5px;
  color: var(--rd-text-2);
  line-height: 1.6;
  flex: 1;
}
.planned {
  margin-bottom: 14px;
}
.planned-list {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}
.planned-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: 1px dashed #cfd6e2;
  border-radius: 6px;
  padding: 6px 12px;
  color: var(--rd-text-2);
  background: #fafbfc;
  font-size: 13px;
}
.planned-item .muted {
  font-size: 12px;
  margin-left: 4px;
}
.pass {
  color: #16a34a;
}
.fail {
  color: #dc2626;
}
@media (max-width: 768px) {
  .purpose-row {
    grid-template-columns: 1fr;
  }
}
</style>
