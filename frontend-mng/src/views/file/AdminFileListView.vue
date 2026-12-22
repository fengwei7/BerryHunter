<script setup lang="ts">
import type { VNode } from 'vue'
import { computed, h, onMounted, reactive, ref } from 'vue'
import type { DataTableColumns } from 'naive-ui'
import {
  NButton,
  NCard,
  NDataTable,
  NIcon,
  NImage,
  NInput,
  NPopconfirm,
  NSpace,
  NTag,
  useMessage,
} from 'naive-ui'
import { DownloadOutline, RefreshOutline, TrashOutline } from '@vicons/ionicons5'
import * as adminFileApi from '@/api/admin-file'
import type { AdminFileVO } from '@/api/types'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const message = useMessage()

const loading = ref(false)
const rows = ref<AdminFileVO[]>([])
const page = ref(1)
const pageSize = ref(20)
const itemCount = ref(0)

const filters = reactive({
  fileName: '',
  startDate: null as string | null,
  endDate: null as string | null,
})

const canDelete = computed(() => auth.hasPermission('file:delete'))

async function loadData() {
  loading.value = true
  try {
    const result = await adminFileApi.listAdminFiles(page.value, pageSize.value, {
      fileName: filters.fileName || undefined,
      startDate: filters.startDate || undefined,
      endDate: filters.endDate || undefined,
    })
    rows.value = result.records
    itemCount.value = result.total
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

function handlePageChange(p: number) {
  page.value = p
  loadData()
}

function handlePageSizeChange(size: number) {
  pageSize.value = size
  page.value = 1
  loadData()
}

function handleSearch() {
  page.value = 1
  loadData()
}

async function handleDelete(row: AdminFileVO) {
  try {
    await adminFileApi.deleteAdminFile(row.fileCode)
    message.success('文件已删除')
    loadData()
  } catch {
    // 拦截器已提示
  }
}

function formatSize(size?: number): string {
  if (size == null) return '-'
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(2)} KB`
  return `${(size / 1024 / 1024).toFixed(2)} MB`
}

const columns = computed<DataTableColumns<AdminFileVO>>(() => [
  {
    title: '预览',
    key: 'preview',
    width: 80,
    render: (row) =>
      row.url.match(/\.(png|jpe?g|gif|webp)$/i)
        ? h(NImage, { src: row.url, width: 48, height: 48, style: 'border-radius:4px' })
        : h(NTag, { size: 'small', bordered: false }, { default: () => row.mimeType || '未知' }),
  },
  {
    title: '原始文件名',
    key: 'originalName',
    minWidth: 180,
    ellipsis: { tooltip: true },
    render: (row) => row.originalName || '-',
  },
  { title: 'fileCode', key: 'fileCode', minWidth: 180, ellipsis: { tooltip: true } },
  {
    title: '大小',
    key: 'size',
    width: 100,
    render: (row) => formatSize(row.size),
  },
  {
    title: 'MIME',
    key: 'mimeType',
    width: 140,
    render: (row) => row.mimeType || '-',
  },
  { title: '上传时间', key: 'createTime', width: 170, render: (row) => row.createTime || '-' },
  {
    title: '操作',
    key: 'actions',
    width: 140,
    fixed: 'right',
    render: (row) => {
      const buttons: VNode[] = []
      buttons.push(
        h(
          NButton,
          {
            size: 'small',
            quaternary: true,
            type: 'primary',
            tag: 'a',
            href: row.url,
            target: '_blank',
          },
          {
            default: () => '下载',
            icon: () => h(NIcon, null, { default: () => h(DownloadOutline) }),
          },
        ),
      )
      if (canDelete.value) {
        buttons.push(
          h(
            NPopconfirm,
            { onPositiveClick: () => handleDelete(row) },
            {
              trigger: () =>
                h(
                  NButton,
                  { size: 'small', quaternary: true, type: 'error' },
                  {
                    default: () => '删除',
                    icon: () => h(NIcon, null, { default: () => h(TrashOutline) }),
                  },
                ),
              default: () => '确定删除该文件吗？',
            },
          ),
        )
      }
      return h(NSpace, { size: 4 }, { default: () => buttons })
    },
  },
])

onMounted(loadData)
</script>

<template>
  <n-card :bordered="false" title="文件管理">
    <template #header-extra>
      <n-space>
        <n-input
          v-model:value="filters.fileName"
          placeholder="文件名关键词"
          clearable
          style="width: 200px"
          @keyup.enter="handleSearch"
        />
        <n-button size="small" quaternary @click="handleSearch">
          <template #icon
            ><n-icon><RefreshOutline /></n-icon
          ></template>
          查询
        </n-button>
        <n-button size="small" quaternary @click="loadData">
          <template #icon
            ><n-icon><RefreshOutline /></n-icon
          ></template>
          刷新
        </n-button>
      </n-space>
    </template>
    <n-data-table
      remote
      :loading="loading"
      :columns="columns"
      :data="rows"
      :row-key="(row: AdminFileVO) => row.fileCode"
      :pagination="{
        page,
        pageSize,
        itemCount,
        showSizePicker: true,
        pageSizes: [10, 20, 50],
        prefix: (info: { itemCount?: number }) => `共 ${info.itemCount ?? 0} 条`,
      }"
      :scroll-x="1000"
      @update:page="handlePageChange"
      @update:page-size="handlePageSizeChange"
    />
  </n-card>
</template>
