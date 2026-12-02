<template>
  <el-card shadow="never">
    <el-result icon="info" :title="`${module} · 开发中`" :sub-title="`本页面由 ${owner} 负责，按排期在第 14～15 周实现。`" />
  </el-card>
</template>
<script setup>
defineProps({ module: String, owner: String })
</script>
