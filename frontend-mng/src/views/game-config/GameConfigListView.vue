<script setup lang="ts">
import type { VNode } from 'vue'
import { h, onMounted, reactive, ref } from 'vue'
import type { DataTableColumns, FormInst, FormRules } from 'naive-ui'
import {
  NButton,
  NCard,
  NDataTable,
  NForm,
  NFormItem,
  NInput,
  NModal,
  NPopconfirm,
  NSpace,
  NTag,
  NTooltip,
  useMessage,
} from 'naive-ui'
import { AddOutline, RefreshOutline } from '@vicons/ionicons5'
import * as configApi from '@/api/game-config'
import type { GameConfigVersion } from '@/api/game-config'

const message = useMessage()
const loading = ref(false)
const rows = ref<GameConfigVersion[]>([])

const CORE_TABLES = ['combat', 'loot', 'affix', 'ai', 'dog_tag', 'map_generation', 'trader']

async function loadData() {
  loading.value = true
  try {
    rows.value = await configApi.listGameConfigs()
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

async function handleRefreshCache() {
  try {
    await configApi.refreshGameConfigCache()
    message.success('配置缓存已刷新')
    await loadData()
  } catch {
    // 拦截器已提示
  }
}

function prettyContent(content: string): string {
  try {
    return JSON.stringify(JSON.parse(content), null, 2)
  } catch {
    return content
  }
}

const columns: DataTableColumns<GameConfigVersion> = [
  {
    title: '配置名',
    key: 'configName',
    width: 180,
    render: (row) =>
      h(
        NSpace,
        { size: 6, align: 'center' },
        {
          default: () => [
            h('span', null, row.configName),
            CORE_TABLES.includes(row.configName)
              ? h(NTag, { size: 'small', type: 'info', bordered: false }, { default: () => '核心' })
              : h(NTag, { size: 'small', bordered: false }, { default: () => '扩展' }),
          ],
        },
      ),
  },
  { title: '版本号', key: 'configVersion', width: 160 },
  {
    title: '内容摘要',
    key: 'contentHash',
    width: 150,
    render: (row) => (row.contentHash ? `${row.contentHash.slice(0, 12)}…` : '-'),
  },
  {
    title: '内容大小',
    key: 'content',
    width: 110,
    render: (row) => `${row.content?.length ?? 0} 字符`,
  },
  {
    title: '更新时间',
    key: 'updateTime',
    width: 190,
    render: (row) => row.updateTime || row.createTime || '-',
  },
  {
    title: '操作',
    key: 'actions',
    width: 170,
    fixed: 'right',
    render: (row) => {
      const buttons: VNode[] = [
        h(
          NButton,
          { size: 'small', quaternary: true, type: 'primary', onClick: () => openEdit(row) },
          { default: () => '编辑 JSON' },
        ),
      ]
      const isCore = CORE_TABLES.includes(row.configName)
      buttons.push(
        h(
          NPopconfirm,
          { onPositiveClick: () => handleDelete(row) },
          {
            trigger: () =>
              h(
                NTooltip,
                { disabled: !isCore },
                {
                  trigger: () =>
                    h(
                      NButton,
                      { size: 'small', quaternary: true, type: 'error', disabled: isCore },
                      { default: () => '删除' },
                    ),
                  default: () => '核心配置表不允许删除',
                },
              ),
            default: () => `确定删除配置表「${row.configName}」吗？`,
          },
        ),
      )
      return h(NSpace, { size: 4 }, { default: () => buttons })
    },
  },
]

// ---------- 新建 / 编辑 ----------
const editVisible = ref(false)
const saving = ref(false)
const editFormRef = ref<FormInst | null>(null)
const isEdit = ref(false)
const originalName = ref('')
const editModel = reactive({
  configName: '',
  configVersion: '',
  content: '{\n}',
})

const editRules: FormRules = {
  configName: [
    { required: true, message: '请输入配置名', trigger: ['input', 'blur'] },
    {
      pattern: /^[a-zA-Z][a-zA-Z0-9_-]*$/,
      message: '以字母开头，仅含字母、数字、下划线或中划线',
      trigger: ['input', 'blur'],
    },
  ],
  configVersion: [
    { required: true, message: '请输入版本号', trigger: ['input', 'blur'] },
    { max: 32, message: '版本号长度不能超过32', trigger: ['input', 'blur'] },
  ],
  content: [{ required: true, message: '请输入 JSON 内容', trigger: ['input', 'blur'] }],
}

function openCreate() {
  isEdit.value = false
  originalName.value = ''
  editModel.configName = ''
  editModel.configVersion = ''
  editModel.content = '{\n}'
  editVisible.value = true
}

function openEdit(row: GameConfigVersion) {
  isEdit.value = true
  originalName.value = row.configName
  editModel.configName = row.configName
  editModel.configVersion = row.configVersion
  editModel.content = prettyContent(row.content)
  editVisible.value = true
}

function formatJson() {
  try {
    editModel.content = JSON.stringify(JSON.parse(editModel.content), null, 2)
    message.success('JSON 已格式化')
  } catch (e: any) {
    message.error(`JSON 格式错误：${e?.message || '无法解析'}`)
  }
}

async function saveConfig() {
  if (saving.value) return
  try {
    await editFormRef.value?.validate()
  } catch {
    return
  }
  try {
    JSON.parse(editModel.content)
  } catch (e: any) {
    message.error(`JSON 格式错误：${e?.message || '无法解析'}`)
    return
  }
  saving.value = true
  try {
    if (isEdit.value) {
      await configApi.updateGameConfig(originalName.value, {
        configVersion: editModel.configVersion,
        content: editModel.content,
      })
      message.success('配置已更新，缓存已刷新')
    } else {
      await configApi.createGameConfig({
        configName: editModel.configName,
        configVersion: editModel.configVersion,
        content: editModel.content,
      })
      message.success('配置已创建，缓存已刷新')
    }
    editVisible.value = false
    await loadData()
  } catch {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}

async function handleDelete(row: GameConfigVersion) {
  try {
    await configApi.deleteGameConfig(row.configName)
    message.success('配置已删除')
    await loadData()
  } catch {
    // 拦截器已提示
  }
}

onMounted(() => {
  void loadData()
})
</script>

<template>
  <NCard title="游戏配置" :bordered="false">
    <template #header-extra>
      <NSpace>
        <NButton type="primary" @click="openCreate">
          <template #icon><AddOutline /></template>
          新增配置表
        </NButton>
        <NButton :loading="loading" @click="handleRefreshCache">
          <template #icon><RefreshOutline /></template>
          刷新缓存
        </NButton>
      </NSpace>
    </template>
    <NDataTable
      :columns="columns"
      :data="rows"
      :loading="loading"
      :row-key="(row: GameConfigVersion) => row.configName"
      :scroll-x="1000"
      size="small"
    />
  </NCard>

  <NModal
    v-model:show="editVisible"
    preset="card"
    :title="isEdit ? `编辑配置：${originalName}` : '新增配置表'"
    style="width: 860px; max-width: 94vw"
    :mask-closable="false"
  >
    <NForm ref="editFormRef" :model="editModel" :rules="editRules" label-placement="left" label-width="90">
      <NFormItem label="配置名" path="configName">
        <NInput v-model:value="editModel.configName" :disabled="isEdit" placeholder="如 combat" />
      </NFormItem>
      <NFormItem label="版本号" path="configVersion">
        <NInput v-model:value="editModel.configVersion" placeholder="如 2026-12-24-1" />
      </NFormItem>
      <NFormItem label="JSON 内容" path="content">
        <NInput
          v-model:value="editModel.content"
          type="textarea"
          :autosize="{ minRows: 16, maxRows: 26 }"
          style="font-family: monospace; font-size: 13px"
          placeholder="配置 JSON 内容"
        />
      </NFormItem>
    </NForm>
    <template #footer>
      <NSpace justify="space-between" style="width: 100%">
        <NButton @click="formatJson">格式化 JSON</NButton>
        <NSpace>
          <NButton @click="editVisible = false">取消</NButton>
          <NButton type="primary" :loading="saving" @click="saveConfig">
            {{ isEdit ? '保存并刷新缓存' : '创建并刷新缓存' }}
          </NButton>
        </NSpace>
      </NSpace>
    </template>
  </NModal>
</template>
