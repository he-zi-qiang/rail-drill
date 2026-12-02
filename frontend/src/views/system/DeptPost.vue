<template>
  <div class="page">
    <el-card shadow="never">
      <template #header>
        <div class="hd"><span>部门管理</span><el-button type="primary" size="small" @click="openDept(null, 0)">新增顶级部门</el-button></div>
      </template>
      <el-table :data="depts" row-key="id" size="small" border default-expand-all v-loading="loading" :tree-props="{ children: 'children' }">
        <el-table-column prop="deptName" label="部门名称" min-width="200" />
        <el-table-column label="类型" width="110"><template #default="{ row }"><el-tag size="small" :type="TYPES[row.deptType]?.tag">{{ TYPES[row.deptType]?.label || row.deptType }}</el-tag></template></el-table-column>
        <el-table-column label="负责人" width="100"><template #default="{ row }">{{ row.leaderName || '—' }}</template></el-table-column>
        <el-table-column prop="userCount" label="直属用户" width="80" />
        <el-table-column prop="sort" label="排序" width="60" />
        <el-table-column label="操作" width="190">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDept(null, row.id)">新增下级</el-button>
            <el-button link type="primary" @click="openDept(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="muted tip">删除为逻辑删除；部门下还有下级部门或用户时不能删除。</div>
    </el-card>

    <el-card shadow="never">
      <template #header>岗位管理</template>
      <el-table :data="posts" size="small" border>
        <el-table-column prop="postCode" label="编码" width="150" />
        <el-table-column prop="postName" label="岗位名称" min-width="120" />
        <el-table-column label="证书有效期" width="110"><template #default="{ row }">{{ row.certValidMonths }} 个月</template></el-table-column>
        <el-table-column label="理论及格线" width="100"><template #default="{ row }">{{ Number(row.examPassScore) }} 分</template></el-table-column>
        <el-table-column label="演练及格线" width="100"><template #default="{ row }">{{ Number(row.drillPassScore) }} 分</template></el-table-column>
        <el-table-column prop="userCount" label="人数" width="70" />
        <el-table-column label="操作" width="80"><template #default="{ row }"><el-button link type="primary" @click="openPost(row)">编辑</el-button></template></el-table-column>
      </el-table>
      <div class="muted tip">及格线与有效期用于资格评定和发证，修改后对之后的评定生效。</div>
    </el-card>

    <el-dialog v-model="deptOpen" :title="deptForm.id ? '编辑部门' : '新增部门'" width="460px">
      <el-form :model="deptForm" label-width="80px">
        <el-form-item label="上级部门">
          <el-tree-select v-model="deptForm.parentId" :data="parentOptions" check-strictly :render-after-expand="false" default-expand-all
            :props="{ label: 'label', children: 'children', disabled: 'disabled' }" node-key="id" style="width: 100%" />
        </el-form-item>
        <el-form-item label="部门名称"><el-input v-model="deptForm.deptName" maxlength="64" /></el-form-item>
        <el-form-item label="类型">
          <el-select v-model="deptForm.deptType"><el-option v-for="(v, k) in TYPES" :key="k" :label="v.label" :value="k" /></el-select>
        </el-form-item>
        <el-form-item label="负责人">
          <el-select v-model="deptForm.leaderUserId" clearable filterable placeholder="可选">
            <el-option v-for="u in users" :key="u.id" :label="`${u.realName}（${u.username}）`" :value="Number(u.id)" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序"><el-input-number v-model="deptForm.sort" :min="0" :max="9999" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="deptOpen = false">取消</el-button><el-button type="primary" @click="saveDept">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="postOpen" title="编辑岗位" width="440px">
      <el-form :model="postForm" label-width="100px">
        <el-form-item label="岗位名称"><el-input v-model="postForm.postName" maxlength="32" /></el-form-item>
        <el-form-item label="证书有效月数"><el-input-number v-model="postForm.certValidMonths" :min="1" :max="120" /></el-form-item>
        <el-form-item label="理论及格线"><el-input-number v-model="postForm.examPassScore" :min="0" :max="100" :precision="1" /></el-form-item>
        <el-form-item label="演练及格线"><el-input-number v-model="postForm.drillPassScore" :min="0" :max="100" :precision="1" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="postOpen = false">取消</el-button><el-button type="primary" @click="savePost">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getDeptTree, createDept, updateDept, deleteDept, getPosts, updatePost, getUsers } from '@/api/system'

const TYPES = { COMPANY: { label: '公司', tag: 'danger' }, LINE_CENTER: { label: '线路中心', tag: 'warning' }, STATION: { label: '车站', tag: 'success' } }
const depts = ref([]); const posts = ref([]); const users = ref([]); const loading = ref(false)
const deptOpen = ref(false); const postOpen = ref(false)
const deptForm = reactive({ id: null, parentId: 0, deptName: '', deptType: 'STATION', leaderUserId: null, sort: 0 })
const postForm = reactive({ id: null, postName: '', certValidMonths: 24, examPassScore: 60, drillPassScore: 80 })

async function loadDepts() { loading.value = true; try { depts.value = await getDeptTree() } finally { loading.value = false } }
async function loadPosts() { posts.value = await getPosts() }
onMounted(async () => {
  await Promise.all([loadDepts(), loadPosts()])
  users.value = await getUsers()
})

// 上级部门选项：加一个“无（顶级）”，编辑时禁用自身及其下级
const parentOptions = computed(() => {
  const mark = (nodes, disabled) => nodes.map((n) => {
    const self = disabled || (deptForm.id && n.id === deptForm.id)
    return { id: n.id, label: n.deptName, disabled: !!self, children: mark(n.children || [], self) }
  })
  return [{ id: 0, label: '无（顶级部门）', children: [] }, ...mark(depts.value, false)]
})

function openDept(row, parentId) {
  if (row) Object.assign(deptForm, { id: row.id, parentId: row.parentId, deptName: row.deptName, deptType: row.deptType, leaderUserId: row.leaderUserId ?? null, sort: row.sort ?? 0 })
  else Object.assign(deptForm, { id: null, parentId, deptName: '', deptType: parentId === 0 ? 'COMPANY' : 'STATION', leaderUserId: null, sort: 0 })
  deptOpen.value = true
}

async function saveDept() {
  if (!deptForm.deptName.trim()) return ElMessage.warning('请填写部门名称')
  const data = { parentId: deptForm.parentId ?? 0, deptName: deptForm.deptName, deptType: deptForm.deptType, leaderUserId: deptForm.leaderUserId || null, sort: deptForm.sort }
  if (deptForm.id) await updateDept(deptForm.id, data)
  else await createDept(data)
  ElMessage.success('已保存'); deptOpen.value = false; await loadDepts()
}

async function remove(row) {
  await ElMessageBox.confirm(`确定删除部门“${row.deptName}”？`, '删除部门', { type: 'warning' })
  await deleteDept(row.id)
  ElMessage.success('已删除'); await loadDepts()
}

function openPost(row) {
  Object.assign(postForm, { id: row.id, postName: row.postName, certValidMonths: row.certValidMonths, examPassScore: Number(row.examPassScore), drillPassScore: Number(row.drillPassScore) })
  postOpen.value = true
}

async function savePost() {
  if (!postForm.postName.trim()) return ElMessage.warning('请填写岗位名称')
  const { id, ...data } = postForm
  await updatePost(id, data)
  ElMessage.success('已保存'); postOpen.value = false; await loadPosts()
}
</script>

<style scoped>
.page { display: flex; flex-direction: column; gap: 12px; }
.hd { display: flex; justify-content: space-between; align-items: center; }
.muted { color: #909399; font-size: 12px; }
.tip { margin-top: 8px; }
</style>
