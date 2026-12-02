<template>
  <el-card shadow="never">
    <template #header>
      <div class="hd"><span>规章知识库文档</span><el-button type="primary" size="small" @click="open = true">上传文档</el-button></div>
    </template>
    <el-table :data="docs" size="small" border>
      <el-table-column prop="docCode" label="编码" width="80" />
      <el-table-column prop="title" label="标题" min-width="220" />
      <el-table-column label="类型" width="90"><template #default="{ row }">{{ { REGULATION: '法规', PLAN: '预案', STANDARD: '作业标准' }[row.docType] }}</template></el-table-column>
      <el-table-column label="标注" width="100"><template #default="{ row }"><el-tag v-if="row.isSimulated" size="small" type="warning">教学模拟</el-tag></template></el-table-column>
      <el-table-column prop="chunkCount" label="切片数" width="80" />
      <el-table-column label="状态" width="90"><template #default="{ row }"><el-tag size="small" type="success">{{ row.parseStatus }}</el-tag></template></el-table-column>
      <el-table-column label="操作" width="100"><template #default="{ row }"><el-button link type="primary" @click="showChunks(row)">查看切片</el-button></template></el-table-column>
    </el-table>
    <el-drawer v-model="drawer" :title="current?.title" size="50%">
      <el-table :data="chunks" size="small" border>
        <el-table-column prop="clauseCode" label="条款编码" width="110" />
        <el-table-column prop="content" label="内容" />
        <el-table-column prop="sceneTags" label="场景" width="140" />
      </el-table>
    </el-drawer>
    <el-dialog v-model="open" title="上传规章文档" width="480px">
      <el-form label-width="80px">
        <el-form-item label="文档编码"><el-input v-model="form.docCode" placeholder="如 YA02" /></el-form-item>
        <el-form-item label="标题"><el-input v-model="form.title" /></el-form-item>
        <el-form-item label="场景标签"><el-input v-model="form.sceneTag" placeholder="如 STATION_FIRE" /></el-form-item>
        <el-form-item label="教学模拟"><el-switch v-model="form.simulated" /></el-form-item>
        <el-form-item label="文件"><input type="file" accept=".pdf,.txt,.md" @change="(e) => (file = e.target.files[0])" /></el-form-item>
        <div class="muted">支持可提取文本的 PDF 或文本文件，按“第X条”或“X.Y”自动切片。</div>
      </el-form>
      <template #footer><el-button @click="open = false">取消</el-button><el-button type="primary" :disabled="!file || !form.docCode" @click="upload">上传</el-button></template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'

const docs = ref([]); const chunks = ref([]); const drawer = ref(false); const current = ref(null); const open = ref(false); const file = ref(null)
const form = reactive({ docCode: '', title: '', sceneTag: 'GENERAL', simulated: true })
const load = async () => { docs.value = await http.get('/kb/documents') }
onMounted(load)
async function showChunks(row) { current.value = row; chunks.value = await http.get(`/kb/documents/${row.id}/chunks`); drawer.value = true }
async function upload() {
  const fd = new FormData()
  fd.append('file', file.value); Object.entries(form).forEach(([k, v]) => fd.append(k, v))
  const r = await http.post('/kb/documents', fd)
  ElMessage.success(`已入库，切片 ${r.chunkCount} 条`); open.value = false; await load()
}
</script>

<style scoped>
.hd { display: flex; justify-content: space-between; align-items: center; }
.muted { color: #909399; font-size: 12px; }
</style>
