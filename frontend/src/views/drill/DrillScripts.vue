<template>
  <div class="page">
    <el-card shadow="never">
      <template #header>
        <div class="hd"><span>演练剧本</span><el-button type="primary" size="small" @click="openImport()">导入剧本 JSON</el-button></div>
      </template>
      <el-alert type="info" :closable="false" show-icon class="mb"
        title="剧本以 JSON 导入，校验通过后为草稿，发布后学员可用。同名剧本再次导入会生成新版本，发布新版本时旧版本自动归档，历史演练记录仍按原版本回放。" />
      <el-table :data="list" size="small" border>
        <el-table-column prop="title" label="剧本" min-width="160" />
        <el-table-column prop="sceneType" label="场景" width="150" />
        <el-table-column label="岗位" width="90"><template #default="{ row }">{{ POSTS[row.postId] }}</template></el-table-column>
        <el-table-column label="版本" width="60"><template #default="{ row }">v{{ row.version }}</template></el-table-column>
        <el-table-column prop="nodeCount" label="节点数" width="70" />
        <el-table-column prop="passScore" label="及格线" width="70" />
        <el-table-column label="状态" width="90"><template #default="{ row }"><el-tag size="small" :type="ST[row.status].type">{{ ST[row.status].label }}</el-tag></template></el-table-column>
        <el-table-column label="操作" width="220">
          <template #default="{ row }">
            <el-button link type="primary" @click="openImport(row)">导出/改版</el-button>
            <el-button v-if="row.status === 'DRAFT'" link type="success" @click="act(row, 'publish')">发布</el-button>
            <el-button v-if="row.status === 'PUBLISHED'" link type="warning" @click="act(row, 'archive')">归档</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
    <el-dialog v-model="dlg" :title="base ? `基于 ${base.title} v${base.version} 修改后导入为新版本` : '导入剧本 JSON'" width="760px">
      <el-input v-model="json" type="textarea" :rows="20" class="mono" placeholder="粘贴剧本 JSON：{ script: {...}, nodes: [...] }" />
      <el-alert v-if="errors.length" type="error" :closable="false" class="mt" title="校验未通过">
        <div v-for="(e, i) in errors" :key="i">{{ e }}</div>
      </el-alert>
      <template #footer><el-button @click="dlg = false">取消</el-button><el-button type="primary" @click="doImport">校验并导入</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'
import { POSTS } from '@/utils/dict'

const ST = { DRAFT: { label: '草稿', type: 'info' }, PUBLISHED: { label: '已发布', type: 'success' }, ARCHIVED: { label: '已归档', type: 'info' } }
const list = ref([])
const dlg = ref(false)
const json = ref('')
const base = ref(null)
const errors = ref([])
const load = async () => { list.value = await http.get('/drill/scripts/admin') }
onMounted(load)
async function openImport(row) {
  base.value = row || null
  errors.value = []
  if (row) {
    const d = await http.get(`/drill/scripts/admin/${row.id}/export`)
    json.value = JSON.stringify({ script: d.script, nodes: d.nodes }, null, 2)
  } else json.value = ''
  dlg.value = true
}
async function doImport() {
  errors.value = []
  let body
  try { body = JSON.parse(json.value) } catch (e) { errors.value = ['JSON 格式错误：' + e.message]; return }
  try {
    const r = await http.post('/drill/scripts/admin/import', body, { silent: true })
    ElMessage.success(`已导入为草稿 v${r.version}`)
    dlg.value = false
    await load()
  } catch (e) {
    const msg = e?.msg || e?.message || '导入失败'
    errors.value = msg.includes('：') ? msg.split('：').slice(1).join('：').split('；') : [msg]
  }
}
async function act(row, op) { await http.put(`/drill/scripts/admin/${row.id}/${op}`); ElMessage.success(op === 'publish' ? '已发布' : '已归档'); await load() }
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 12px; }
.hd { display: flex; justify-content: space-between; align-items: center; }
.mb { margin-bottom: 12px; }
.mt { margin-top: 10px; }
.mono :deep(textarea) { font-family: Consolas, Menlo, monospace; font-size: 12px; }
</style>
