<template>
  <el-card shadow="never" class="qa">
    <template #header>规章问答 <span class="muted">回答只依据知识库条款，结论后的 [S1] 可展开查看原文</span></template>
    <div class="msgs" ref="box">
      <div v-if="!list.length" class="empty">试试问：“站台门夹人夹物时首先要做什么？”或“3.4 条是怎么规定的？”</div>
      <div v-for="(m, i) in list" :key="i" :class="['msg', m.role]">
        <div class="bubble">{{ m.text }}<span v-if="m.loading" class="cursor">▍</span></div>
        <el-tag v-if="m.mode === 'REFUSED'" size="small" type="info">未检索到依据，已拒答</el-tag>
        <el-tag v-if="m.mode === 'RETRIEVAL_ONLY'" size="small" type="warning">AI 不可用，展示条款原文</el-tag>
        <el-collapse v-if="m.citations?.length" class="cites">
          <el-collapse-item v-for="c in m.citations" :key="c.ref" :title="`[${c.ref}] ${c.doc} ${c.articleNo}（${c.clauseCode}）`">
            <el-tag v-if="c.simulated" size="small" type="warning">教学模拟</el-tag> {{ c.content }}
          </el-collapse-item>
        </el-collapse>
        <div v-if="m.role === 'ai' && !m.loading && m.logId" class="fb">
          <span class="muted">这个回答有帮助吗？</span>
          <el-button size="small" :type="m.feedback === 1 ? 'success' : 'default'" :plain="m.feedback !== 1" :icon="CircleCheck" @click="feedback(m, true)">有用</el-button>
          <el-button size="small" :type="m.feedback === -1 ? 'danger' : 'default'" :plain="m.feedback !== -1" :icon="CircleClose" @click="feedback(m, false)">没用</el-button>
          <span v-if="m.feedback" class="muted">感谢反馈{{ m.feedback === -1 ? '，教员会据此完善知识库' : '' }}</span>
        </div>
      </div>
    </div>
    <div class="input">
      <el-input v-model="q" maxlength="200" show-word-limit placeholder="输入问题" @keyup.enter="ask" />
      <el-button type="primary" :loading="busy" :disabled="!q.trim()" @click="ask">提问</el-button>
    </div>
  </el-card>
</template>

<script setup>
import { ref, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import { CircleCheck, CircleClose } from '@element-plus/icons-vue'
import { streamPost } from '@/api/sse'
import http from '@/api/http'

const q = ref(''); const list = ref([]); const busy = ref(false); const box = ref(null)
const down = () => nextTick(() => { if (box.value) box.value.scrollTop = box.value.scrollHeight })
async function ask() {
  const question = q.value.trim(); q.value = ''
  list.value.push({ role: 'me', text: question })
  const a = { role: 'ai', text: '', loading: true, citations: [] }
  list.value.push(a); busy.value = true; down()
  try {
    await streamPost('/api/kb/qa/stream', { question }, (ev, d) => {
      if (ev === 'citations') a.citations = d
      if (ev === 'delta') { a.text += d.text; down() }
      if (ev === 'done') { a.mode = d.mode; a.logId = d.logId }
    })
  } catch (e) { a.text = e.message; ElMessage.error(e.message) } finally { a.loading = false; busy.value = false }
}
// 有用 / 没用反馈，可改判
async function feedback(m, useful) {
  const v = useful ? 1 : -1
  if (m.feedback === v) return
  await http.put(`/kb/qa-logs/${m.logId}/feedback`, { useful })
  m.feedback = v
}
</script>

<style scoped>
.qa :deep(.el-card__body) { display: flex; flex-direction: column; height: calc(100vh - 190px); min-height: 460px; }
.muted { color: #909399; font-size: 12px; margin-left: 8px; }
.msgs { flex: 1; overflow-y: auto; }
.empty { color: #909399; text-align: center; margin-top: 60px; }
.msg { margin: 10px 0; max-width: 80%; }
.msg.me { margin-left: auto; text-align: right; }
.bubble { display: inline-block; padding: 8px 12px; border-radius: 8px; background: #f4f6fa; line-height: 1.7; white-space: pre-wrap; text-align: left; }
.msg.me .bubble { background: #409eff; color: #fff; }
.cites { margin-top: 6px; }
.cursor { animation: blink 1s infinite; } @keyframes blink { 50% { opacity: 0; } }
.fb { display: flex; align-items: center; gap: 6px; margin-top: 6px; }
.fb .muted { margin-left: 0; }
.input { display: flex; gap: 8px; margin-top: 8px; }
</style>
