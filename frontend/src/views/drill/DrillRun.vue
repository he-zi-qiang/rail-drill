<template>
  <div class="drill-run" v-if="run">
    <el-card shadow="never" class="head">
      <div class="head-row">
        <div>
          <span class="title">{{ run.scriptName }}</span>
          <el-tag size="small" :type="run.purpose === 'ASSESS' ? 'danger' : 'primary'">{{ run.purpose === 'ASSESS' ? '考核模式' : '练习模式' }}</el-tag>
          <el-tag size="small" :type="run.mode === 'AI' ? 'success' : 'warning'">{{ run.mode === 'AI' ? 'AI 对话模式' : run.degraded ? '剧情树模式（AI 降级）' : '剧情树模式' }}</el-tag>
          <el-tag size="small" type="info">教学模拟</el-tag>
        </div>
        <div class="meta">
          <span>已用 {{ run.turnNo }} / {{ run.maxTotalTurns }} 轮</span>
          <span>用时 {{ run.elapsed }}</span>
          <el-tag size="small" :type="backend === 'UP' ? 'success' : 'info'">后端 {{ backend === 'UP' ? '已联通' : '未连接（使用模拟数据）' }}</el-tag>
          <el-button v-if="run.status === 'RUNNING'" :type="run.finished ? 'primary' : 'danger'" plain size="small" @click="finish">结束演练</el-button>
          <el-button v-else-if="run.status !== 'ABORTED'" type="primary" plain size="small" @click="router.push(`/drill/report/${run.recordId}`)">查看评分报告</el-button>
        </div>
      </div>
    </el-card>

    <div class="body">
      <el-card shadow="never" class="chat">
        <div class="msgs" ref="box">
          <template v-for="(m, i) in run.messages" :key="i">
            <div v-if="m.speaker === 'SYSTEM' || !SPEAKER[m.speaker]" class="sys">{{ m.text }}</div>
            <div v-else :class="['msg', m.speaker === 'STUDENT' ? 'me' : 'ai']">
              <div class="who">{{ SPEAKER[m.speaker] }}</div>
              <div class="bubble">{{ m.text }}<span v-if="m.streaming" class="cursor">▍</span></div>
            </div>
          </template>
        </div>
        <el-alert v-if="run.status === 'ABORTED'" type="warning" :closable="false" show-icon title="本次演练超过 30 分钟没有发言，已自动中止，不评分。考核会占用 1 次机会。" />
        <div v-if="run.status === 'RUNNING' && run.mode === 'TREE' && run.options && !run.finished" class="options">
          <div class="hint">{{ run.degraded ? 'AI 服务暂不可用，已切换为剧情树模式，请选择你的处置方式：' : '请选择你的处置方式：' }}</div>
          <el-radio-group v-model="option" class="opt-group">
            <el-radio v-for="o in run.options" :key="o.id" :value="o.id" border>{{ o.text }}</el-radio>
          </el-radio-group>
          <el-button type="primary" :disabled="!option" @click="sendOption">提交</el-button>
        </div>
        <div v-if="run.status === 'RUNNING' && run.mode !== 'TREE' && !run.finished" class="input">
          <el-input v-model="draft" type="textarea" :rows="3" maxlength="200" show-word-limit placeholder="以站务员身份输入你的处置话术" />
          <el-button type="primary" :loading="sending" :disabled="!draft.trim()" @click="send">发送</el-button>
        </div>
      </el-card>

      <div class="side">
        <el-card shadow="never">
          <template #header>场景事实卡</template>
          <div class="fact">{{ run.factCard }}</div>
        </el-card>
        <el-card shadow="never">
          <template #header>节点进度</template>
          <el-steps direction="vertical" :active="run.currentSeq - 1" finish-status="success">
            <el-step v-for="n in run.nodes" :key="n.seq" :title="`${n.seq}. ${n.title}`">
              <template #description>
                <div class="role">AI 角色：{{ SPEAKER[n.aiRole] }}<span v-if="n.seq === run.currentSeq">，本节点已用 {{ run.nodeTurn }} / {{ n.maxTurns }} 轮</span></div>
                <div v-for="a in n.actions" :key="a.code" class="act">
                  <el-icon :color="run.hits[a.code] ? '#67c23a' : '#c0c4cc'"><CircleCheckFilled v-if="run.hits[a.code]" /><CircleCheck v-else /></el-icon>
                  {{ a.code }} {{ a.name }}
                </div>
              </template>
            </el-step>
          </el-steps>
        </el-card>
      </div>
    </div>
  </div>
  <el-empty v-else-if="denied" description="无法打开这场演练：记录不存在，或不是你本人的演练" />
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { CircleCheck, CircleCheckFilled } from '@element-plus/icons-vue'
import { getRun, finishDrill, TURN_STREAM_URL, USE_MOCK_M1 } from '@/api/drill'
import { useUserStore } from '@/stores/user'

const store = useUserStore()
const SPEAKER = { PASSENGER: 'AI 乘客', DISPATCHER: 'AI 行车调度员', STUDENT: '我（站务员）' }
const route = useRoute()
const router = useRouter()
const run = ref(null)
const draft = ref('')
const option = ref('')
const sending = ref(false)
const backend = ref('DOWN')
const box = ref(null)
const denied = ref(false)

// 用时：以加载时后端给出的已用时间为起点，演练进行中每秒加 1
let clock
function startClock() {
  const [mm, ss] = String(run.value.elapsed || '00:00').split(':').map(Number)
  let sec = (mm || 0) * 60 + (ss || 0)
  clock = setInterval(() => {
    if (!run.value || run.value.finished || run.value.status !== 'RUNNING') return
    sec += 1
    run.value.elapsed = `${String(Math.floor(sec / 60)).padStart(2, '0')}:${String(sec % 60).padStart(2, '0')}`
  }, 1000)
}
onBeforeUnmount(() => clearInterval(clock))

const scrollDown = () => nextTick(() => { if (box.value) box.value.scrollTop = box.value.scrollHeight })

onMounted(async () => {
  try { run.value = await getRun(route.params.recordId) } catch (e) { denied.value = true; return }
  draft.value = run.value.draft || ''
  run.value.messages = run.value.messages.map((m) => ({ ...m, streaming: false }))
  scrollDown()
  startClock()
  try {
    const r = await fetch('/api/ping').then((x) => x.json())
    backend.value = r?.data?.status || 'DOWN'
  } catch (e) { backend.value = 'DOWN' }
})

// 读取 SSE 事件流（POST + fetch，规划文档 ADR-05：不使用 EventSource）
async function streamTurn(text, optionId) {
  const resp = await fetch(TURN_STREAM_URL(run.value.recordId), {
    method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + store.token },
    body: JSON.stringify({ clientTurnId: crypto.randomUUID(), turnNo: run.value.turnNo + 1, text, optionId })
  })
  // 开流之前出错（轮次冲突、超时中止、限流等）后端返回 JSON，不是事件流
  if (!(resp.headers.get('content-type') || '').includes('text/event-stream')) {
    const body = await resp.json().catch(() => ({}))
    throw Object.assign(new Error(body.msg || '发送失败，请重试'), { code: body.code })
  }
  const reader = resp.body.getReader()
  const dec = new TextDecoder()
  run.value.messages.push({ speaker: run.value.nodes[run.value.currentSeq - 1].aiRole, text: '', streaming: true })
  const reply = run.value.messages[run.value.messages.length - 1]      // 取响应式代理，逐段刷新，结束后去掉光标
  let buf = ''
  for (;;) {
    const { value, done } = await reader.read()
    if (done) break
    buf += dec.decode(value, { stream: true })
    const blocks = buf.split('\n\n'); buf = blocks.pop()
    for (const b of blocks) {
      const ev = /event:(\w+)/.exec(b)?.[1]
      const data = JSON.parse(/data:(.*)/.exec(b)?.[1] || '{}')
      if (ev === 'action') { run.value.nodeTurn += 1; data.hits.forEach((c) => (run.value.hits[c] = run.value.nodeTurn)) }
      if (ev === 'state') {
        run.value.currentSeq = data.nodeSeq; run.value.nodeTurn = 0
        run.value.messages.splice(run.value.messages.length - 1, 0, { speaker: 'SYSTEM', text: `第 ${data.nodeSeq} 节点 · ${data.title}` })
      }
      if (ev === 'delta') { reply.speaker = data.speaker; reply.text += data.text; scrollDown() }
      if (ev === 'fallback') { if (run.value.mode === 'AI') { run.value.mode = 'TREE'; run.value.degraded = true }; run.value.options = data.options }
      if (ev === 'done') { run.value.turnNo = data.turnNo; run.value.finished = data.finished }
    }
  }
  reply.streaming = false
}

// 发言失败：提示原因，撤回刚显示的这句话并放回输入框；轮次冲突或演练已结束时重新拉取会话
async function onTurnError(e, text) {
  run.value.messages.pop()
  if (text) draft.value = text
  ElMessage.error(e.message || '发送失败，请重试')
  if ([40902, 40903, 40004].includes(e.code)) run.value = await getRun(route.params.recordId)
}

async function send() {
  const text = draft.value.trim()
  if (!text || sending.value) return
  run.value.messages.push({ speaker: 'STUDENT', text })
  draft.value = ''
  sending.value = true
  scrollDown()
  try {
    if (!USE_MOCK_M1) await streamTurn(text)
    else {
      run.value.turnNo += 1
      run.value.messages.push({ speaker: 'DISPATCHER', text: '收到，同意取消紧停。处置完毕后向我报告。' })
    }
  } catch (e) {
    await onTurnError(e, text)
  } finally {
    sending.value = false
    scrollDown()
  }
}

async function sendOption() {
  const o = run.value.options.find((x) => x.id === option.value)
  if (!o || sending.value) return
  run.value.messages.push({ speaker: 'STUDENT', text: o.text })
  option.value = ''
  sending.value = true
  scrollDown()
  try {
    if (!USE_MOCK_M1) await streamTurn(null, o.id)
  } catch (e) {
    await onTurnError(e)
  } finally {
    sending.value = false
    scrollDown()
  }
}

async function finish() {
  if (USE_MOCK_M1) return router.push('/drill/report/1840')
  await finishDrill(run.value.recordId)
  router.push(`/drill/report/${run.value.recordId}`)
}
</script>

<style scoped>
.head-row { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 8px; }
.title { font-size: 18px; font-weight: 600; margin-right: 10px; }
.head-row .el-tag { margin-right: 6px; }
.meta { display: flex; align-items: center; gap: 12px; color: #606266; font-size: 13px; }
.body { display: grid; grid-template-columns: 1fr 340px; gap: 12px; margin-top: 12px; }
.chat :deep(.el-card__body) { display: flex; flex-direction: column; height: calc(100vh - 230px); min-height: 460px; }
.msgs { flex: 1; overflow-y: auto; padding-right: 6px; }
.sys { text-align: center; color: #909399; font-size: 12px; margin: 10px 0; }
.msg { display: flex; flex-direction: column; margin: 8px 0; max-width: 78%; }
.msg.me { margin-left: auto; align-items: flex-end; }
.who { font-size: 12px; color: #909399; margin-bottom: 2px; }
.bubble { padding: 8px 12px; border-radius: 8px; line-height: 1.6; background: #f4f6fa; }
.msg.me .bubble { background: #409eff; color: #fff; }
.cursor { animation: blink 1s infinite; }
@keyframes blink { 50% { opacity: 0; } }
.input { display: flex; gap: 8px; align-items: flex-end; margin-top: 8px; }
.options { margin-top: 8px; }
.hint { color: #e6a23c; font-size: 13px; margin-bottom: 6px; }
.opt-group { display: flex; flex-direction: column; align-items: stretch; gap: 6px; margin-bottom: 8px; }
.opt-group :deep(.el-radio) { margin-right: 0; height: auto; padding: 8px 12px; white-space: normal; }
.side { display: flex; flex-direction: column; gap: 12px; }
.fact { font-size: 13px; line-height: 1.7; color: #606266; }
.role { font-size: 12px; color: #909399; }
.act { display: flex; align-items: center; gap: 4px; font-size: 13px; color: #303133; margin: 2px 0; }
@media (max-width: 900px) { .body { grid-template-columns: 1fr; } }
</style>
