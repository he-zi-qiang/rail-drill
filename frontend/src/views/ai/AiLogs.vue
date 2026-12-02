<template>
  <div class="page">
    <el-card shadow="never">
      <template #header>故障演示开关</template>
      <div class="switches">
        <div><el-switch v-model="cfg['ai.fault.primary']" @change="saveCfg" /> 模拟主模型（DeepSeek）故障：下一次调用切换到百炼备用模型</div>
        <div><el-switch v-model="cfg['ai.fault.all']" @change="saveCfg" /> 模拟全部模型故障：演练切剧情树、问答展示条款原文、阅卷改为规则估分</div>
      </div>
    </el-card>
    <el-card shadow="never">
      <template #header>
        <div class="hd"><span>AI 调用日志（最近 200 条）</span>
          <div>
            <el-select v-model="scene" placeholder="场景" clearable size="small" class="w" @change="load"><el-option v-for="s in SCENES" :key="s" :label="s" :value="s" /></el-select>
            <el-select v-model="status" placeholder="状态" clearable size="small" class="w" @change="load"><el-option v-for="s in ['SUCCESS', 'FALLBACK', 'FAILED']" :key="s" :label="s" :value="s" /></el-select>
            <el-button size="small" @click="load">刷新</el-button>
          </div>
        </div>
      </template>
      <el-table :data="logs" size="small" border>
        <el-table-column prop="createTime" label="时间" width="160" />
        <el-table-column prop="sceneCode" label="场景" width="120" />
        <el-table-column prop="provider" label="提供方" width="90" />
        <el-table-column prop="model" label="模型" width="120" />
        <el-table-column label="状态" width="100"><template #default="{ row }"><el-tag size="small" :type="{ SUCCESS: 'success', FALLBACK: 'warning', FAILED: 'danger' }[row.status]">{{ row.status }}</el-tag></template></el-table-column>
        <el-table-column prop="fallbackLevel" label="链路级别" width="80" />
        <el-table-column prop="latencyMs" label="耗时 ms" width="80" />
        <el-table-column prop="userId" label="用户" width="60" />
        <el-table-column prop="responseDigest" label="响应摘要" min-width="200" show-overflow-tooltip />
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'

const SCENES = ['DRILL_ACTION', 'DRILL_ROLE', 'DRILL_SCORE', 'KB_QA', 'QGEN', 'GRADE_SUBJ']
const cfg = ref({ 'ai.fault.primary': false, 'ai.fault.all': false })
const logs = ref([]); const scene = ref(''); const status = ref('')
const load = async () => { logs.value = await http.get('/ai/logs', { params: { scene: scene.value, status: status.value } }) }
onMounted(async () => { cfg.value = await http.get('/ai/config'); await load() })
async function saveCfg() { cfg.value = await http.put('/ai/config', cfg.value); ElMessage.success('已更新故障开关') }
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 12px; }
.switches { display: flex; flex-direction: column; gap: 10px; font-size: 14px; }
.hd { display: flex; justify-content: space-between; align-items: center; }
.w { width: 130px; margin-right: 6px; }
</style>
