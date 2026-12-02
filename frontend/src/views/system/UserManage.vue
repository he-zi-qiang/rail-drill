<template>
  <el-card shadow="never">
    <template #header>
      <div class="hd"><span>用户管理</span><el-button type="primary" size="small" @click="open = true">新增用户</el-button></div>
    </template>
    <el-table :data="users" size="small" border v-loading="loading">
      <el-table-column prop="id" label="ID" width="60" />
      <el-table-column prop="username" label="用户名" width="110" />
      <el-table-column prop="realName" label="姓名" width="90" />
      <el-table-column prop="dept" label="部门" min-width="140" />
      <el-table-column label="岗位" width="100"><template #default="{ row }">{{ POSTS[row.postId] || '—' }}</template></el-table-column>
      <el-table-column label="角色" min-width="120"><template #default="{ row }"><el-tag v-for="r in row.roles" :key="r" size="small" class="mr">{{ ROLES[r]?.label || r }}</el-tag></template></el-table-column>
      <el-table-column label="状态" width="120">
        <template #default="{ row }">
          <el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '正常' : '停用' }}</el-tag>
          <el-tag v-if="row.locked" size="small" type="danger" class="ml">已锁定</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="150">
        <template #default="{ row }">
          <el-button link type="primary" @click="toggle(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
          <el-button v-if="row.locked" link type="warning" @click="toggle(row, 1)">解锁</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-dialog v-model="open" title="新增用户" width="460px">
      <el-form :model="form" label-width="70px">
        <el-form-item label="用户名"><el-input v-model="form.username" /></el-form-item>
        <el-form-item label="姓名"><el-input v-model="form.realName" /></el-form-item>
        <el-form-item label="部门"><el-select v-model="form.deptId"><el-option v-for="d in depts" :key="d.id" :label="d.deptName" :value="d.id" /></el-select></el-form-item>
        <el-form-item label="岗位"><el-select v-model="form.postId" clearable><el-option v-for="(v, k) in POSTS" :key="k" :label="v" :value="Number(k)" /></el-select></el-form-item>
        <el-form-item label="角色"><el-select v-model="form.role"><el-option v-for="(v, k) in ROLES" :key="k" :label="v.label" :value="k" /></el-select></el-form-item>
        <el-form-item label="初始密码"><el-input v-model="form.password" type="password" show-password placeholder="6～32 位" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="open = false">取消</el-button><el-button type="primary" @click="save">保存</el-button></template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getUsers, createUser, setUserStatus, getDepts } from '@/api/auth'
import { ROLES, POSTS } from '@/utils/dict'

const users = ref([]); const depts = ref([]); const loading = ref(false); const open = ref(false)
const form = reactive({ username: '', realName: '', deptId: 3, postId: 1, role: 'STUDENT', password: '' })
const load = async () => { loading.value = true; try { users.value = await getUsers() } finally { loading.value = false } }
onMounted(async () => { await load(); depts.value = await getDepts() })
async function save() { await createUser({ ...form }); ElMessage.success('已新增'); open.value = false; await load() }
async function toggle(row, to) { await setUserStatus(row.id, to ?? (row.status === 1 ? 0 : 1)); await load() }
</script>

<style scoped>
.hd { display: flex; justify-content: space-between; align-items: center; }
.mr { margin-right: 4px; } .ml { margin-left: 4px; }
</style>
