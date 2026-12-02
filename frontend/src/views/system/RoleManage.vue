<template>
  <div class="page">
    <el-card shadow="never" class="left">
      <template #header>角色列表</template>
      <el-table :data="roles" size="small" border highlight-current-row v-loading="loading" @current-change="pick">
        <el-table-column prop="roleCode" label="编码" width="120" />
        <el-table-column prop="roleName" label="名称" width="100" />
        <el-table-column label="数据范围" width="130">
          <template #default="{ row }">
            <el-select v-model="row.dataScope" size="small" @change="(v) => save(row, { dataScope: v })" @click.stop>
              <el-option v-for="(v, k) in SCOPES" :key="k" :label="v" :value="k" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column prop="userCount" label="用户数" width="70" />
        <el-table-column prop="menuCount" label="菜单数" width="70" />
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-switch :model-value="row.status === 1" :disabled="row.roleCode === 'ADMIN'" size="small" @click.stop
              @change="(v) => save(row, { status: v ? 1 : 0 })" />
          </template>
        </el-table-column>
      </el-table>
      <div class="muted tip">数据范围：全部 / 本部门 / 仅本人；修改后该角色用户重新登录生效。系统管理员角色不能停用。</div>
    </el-card>

    <el-card shadow="never" class="right">
      <template #header>
        <div class="hd">
          <span>菜单权限{{ current ? ' · ' + current.roleName : '' }}</span>
          <div>
            <el-button size="small" :disabled="!current" @click="expandAll">{{ expanded ? '折叠' : '展开' }}</el-button>
            <el-button type="primary" size="small" :disabled="!current" :loading="saving" @click="saveMenus">保存</el-button>
          </div>
        </div>
      </template>
      <el-empty v-if="!current" description="请在左侧选择一个角色" />
      <el-tree v-else ref="treeRef" :data="menus" node-key="id" show-checkbox :default-expand-all="true" :props="{ label: 'menuName', children: 'children' }" v-loading="treeLoading">
        <template #default="{ data }">
          <span class="node">
            <el-icon v-if="data.icon && Icons[data.icon]" class="ic"><component :is="Icons[data.icon]" /></el-icon>
            {{ data.menuName }}
            <el-tag size="small" :type="data.menuType === 'M' ? 'info' : 'primary'" class="ml">{{ data.menuType === 'M' ? '目录' : '菜单' }}</el-tag>
            <span v-if="data.path" class="muted ml">{{ data.path }}</span>
          </span>
        </template>
      </el-tree>
      <div v-if="current" class="muted tip">勾选菜单后保存，上级目录自动补齐。同一页面在不同目录下可能出现多次（不同角色看到的分组不同）。</div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, nextTick, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import * as Icons from '@element-plus/icons-vue'
import { getRoles, updateRole, getMenuTree, getRoleMenus, saveRoleMenus } from '@/api/system'

const SCOPES = { ALL: '全部数据', DEPT: '本部门', SELF: '仅本人' }
const roles = ref([]); const menus = ref([]); const current = ref(null)
const loading = ref(false); const treeLoading = ref(false); const saving = ref(false); const expanded = ref(true)
const treeRef = ref()

async function loadRoles() {
  loading.value = true
  try { roles.value = await getRoles() } finally { loading.value = false }
}
onMounted(async () => { await loadRoles(); menus.value = await getMenuTree() })

async function save(row, data) {
  try { await updateRole(row.id, data); ElMessage.success('已保存') } finally { await loadRoles() }
}

async function pick(row) {
  if (!row) return
  current.value = row
  treeLoading.value = true
  try {
    const ids = await getRoleMenus(row.id)
    await nextTick()
    treeRef.value?.setCheckedKeys(ids)
  } finally { treeLoading.value = false }
}

function expandAll() {
  expanded.value = !expanded.value
  const nodes = treeRef.value?.store?.nodesMap || {}
  Object.values(nodes).forEach((n) => { n.expanded = expanded.value })
}

async function saveMenus() {
  const ids = [...treeRef.value.getCheckedKeys(), ...treeRef.value.getHalfCheckedKeys()]
  saving.value = true
  try {
    await saveRoleMenus(current.value.id, ids)
    ElMessage.success('菜单权限已保存')
    await loadRoles()
  } finally { saving.value = false }
}
</script>

<style scoped>
.page { display: flex; gap: 12px; align-items: flex-start; flex-wrap: wrap; }
.left { flex: 1 1 560px; min-width: 0; }
.right { flex: 1 1 380px; min-width: 0; }
.hd { display: flex; justify-content: space-between; align-items: center; }
.node { display: inline-flex; align-items: center; font-size: 13px; }
.ic { margin-right: 4px; }
.ml { margin-left: 6px; }
.muted { color: #909399; font-size: 12px; }
.tip { margin-top: 8px; }
</style>
