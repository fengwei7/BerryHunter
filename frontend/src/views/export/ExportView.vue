<script setup lang="ts">
import { NButton, NCard, NIcon, NSpace, NText, useMessage } from 'naive-ui'
import { DownloadOutline, PeopleOutline, ShieldCheckmarkOutline } from '@vicons/ionicons5'
import { exportData } from '@/api/export'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const message = useMessage()

function handleExport(sourceName: 'user' | 'role') {
  if (sourceName === 'user' && !auth.hasPermission('export:execute')) {
    message.error('无权导出用户数据')
    return
  }
  if (sourceName === 'role' && !auth.hasPermission('export:execute')) {
    message.error('无权导出角色数据')
    return
  }
  exportData(sourceName)
  message.success('已开始导出，请留意浏览器下载')
}
</script>

<template>
  <n-card :bordered="false" title="数据导出">
    <n-space vertical :size="24">
      <n-card size="small" title="用户列表导出">
        <n-space align="center" justify="space-between">
          <n-text depth="3">导出全部用户及其角色绑定信息（Excel 格式）</n-text>
          <n-button
            type="primary"
            :disabled="!auth.hasPermission('export:execute')"
            @click="handleExport('user')"
          >
            <template #icon>
              <n-icon><PeopleOutline /></n-icon>
            </template>
            导出用户
          </n-button>
        </n-space>
      </n-card>

      <n-card size="small" title="角色列表导出">
        <n-space align="center" justify="space-between">
          <n-text depth="3">导出全部角色及其权限绑定信息（Excel 格式）</n-text>
          <n-button
            type="primary"
            :disabled="!auth.hasPermission('export:execute')"
            @click="handleExport('role')"
          >
            <template #icon>
              <n-icon><ShieldCheckmarkOutline /></n-icon>
            </template>
            导出角色
          </n-button>
        </n-space>
      </n-card>
    </n-space>
  </n-card>
</template>
