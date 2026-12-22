<script setup lang="ts">
import type { VNode } from 'vue'
import { computed, h, onMounted, reactive, ref } from 'vue'
import type { DataTableColumns, FormInst, FormRules } from 'naive-ui'
import {
  NButton,
  NCard,
  NDataTable,
  NForm,
  NFormItem,
  NIcon,
  NInput,
  NInputNumber,
  NModal,
  NPopconfirm,
  NSelect,
  NSpace,
  NSwitch,
  NTag,
  useMessage,
} from 'naive-ui'
import { AddOutline, RefreshOutline } from '@vicons/ionicons5'
import * as permissionApi from '@/api/permission'
import type { PermissionVO } from '@/api/types'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const message = useMessage()

const loading = ref(false)
const rows = ref<PermissionVO[]>([])

const canCreate = computed(() => auth.hasPermission('permission:create'))
const canUpdate = computed(() => auth.hasPermission('permission:update'))
const canDelete = computed(() => auth.hasPermission('permission:delete'))

const typeOptions = [
  { label: 'API 接口', value: 'API' },
  { label: '菜单', value: 'MENU' },
  { label: '按钮', value: 'BUTTON' },
]

const typeTagType: Record<string, 'info' | 'success' | 'warning'> = {
  API: 'info',
  MENU: 'success',
  BUTTON: 'warning',
}

async function loadData() {
  loading.value = true
  try {
    rows.value = await permissionApi.listPermissions()
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

const columns = computed<DataTableColumns<PermissionVO>>(() => [
  { title: '权限编码', key: 'code', minWidth: 160 },
  { title: '权限名称', key: 'name', minWidth: 130 },
  {
    title: '类型',
    key: 'type',
    width: 100,
    render: (row) =>
      h(
        NTag,
        { size: 'small', type: typeTagType[row.type] ?? 'default', bordered: false },
        { default: () => row.type },
      ),
  },
  { title: '排序', key: 'sort', width: 80, render: (row) => row.sort ?? 0 },
  {
    title: '状态',
    key: 'status',
    width: 90,
    render: (row) =>
      h(
        NTag,
        { size: 'small', type: row.status === 1 ? 'success' : 'error', bordered: false },
        { default: () => (row.status === 1 ? '启用' : '禁用') },
      ),
  },
  {
    title: '备注',
    key: 'remark',
    minWidth: 150,
    ellipsis: { tooltip: true },
    render: (row) => row.remark || '-',
  },
  { title: '创建时间', key: 'createTime', width: 170, render: (row) => row.createTime || '-' },
  {
    title: '操作',
    key: 'actions',
    width: 140,
    fixed: 'right',
    render: (row) => {
      const buttons: VNode[] = []
      if (canUpdate.value) {
        buttons.push(
          h(
            NButton,
            { size: 'small', quaternary: true, type: 'primary', onClick: () => openEdit(row) },
            { default: () => '编辑' },
          ),
        )
      }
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
                  { default: () => '删除' },
                ),
              default: () => `确定删除权限「${row.name}」吗？所有角色的该权限绑定将被清理。`,
            },
          ),
        )
      }
      return h(NSpace, { size: 4 }, { default: () => buttons })
    },
  },
])

// ---------- 新建 / 编辑 ----------
const editVisible = ref(false)
const editLoading = ref(false)
const editFormRef = ref<FormInst | null>(null)
const isEdit = ref(false)
const originalCode = ref('')
const editModel = reactive({
  code: '',
  name: '',
  type: 'API',
  sort: 0 as number | null,
  status: true,
  remark: '',
})

const editRules: FormRules = {
  code: [
    { required: true, message: '请输入权限编码', trigger: ['input', 'blur'] },
    { max: 64, message: '权限编码长度不能超过64', trigger: ['input', 'blur'] },
    {
      pattern: /^[a-zA-Z][a-zA-Z0-9:_-]*$/,
      message: '以字母开头，仅含字母、数字、冒号、下划线或中划线',
      trigger: ['input', 'blur'],
    },
  ],
  name: [
    { required: true, message: '请输入权限名称', trigger: ['input', 'blur'] },
    { max: 64, message: '权限名称长度不能超过64', trigger: ['input', 'blur'] },
  ],
  type: [{ required: true, message: '请选择权限类型', trigger: ['change', 'blur'] }],
  remark: [{ max: 500, message: '备注长度不能超过500', trigger: ['input', 'blur'] }],
}

function openCreate() {
  isEdit.value = false
  originalCode.value = ''
  editModel.code = ''
  editModel.name = ''
  editModel.type = 'API'
  editModel.sort = 0
  editModel.status = true
  editModel.remark = ''
  editVisible.value = true
}

function openEdit(row: PermissionVO) {
  isEdit.value = true
  originalCode.value = row.code
  editModel.code = row.code
  editModel.name = row.name
  editModel.type = row.type
  editModel.sort = row.sort ?? 0
  editModel.status = row.status === 1
  editModel.remark = row.remark || ''
  editVisible.value = true
}

async function submitEdit() {
  try {
    await editFormRef.value?.validate()
  } catch {
    return
  }
  editLoading.value = true
  const dto = {
    code: editModel.code,
    name: editModel.name,
    type: editModel.type,
    sort: editModel.sort,
    status: editModel.status ? 1 : 0,
    remark: editModel.remark || null,
  }
  try {
    if (isEdit.value) {
      await permissionApi.updatePermission(originalCode.value, dto)
      message.success('权限已更新')
    } else {
      await permissionApi.createPermission(dto)
      message.success('权限已创建')
    }
    editVisible.value = false
    loadData()
  } catch {
    // 拦截器已提示
  } finally {
    editLoading.value = false
  }
}

async function handleDelete(row: PermissionVO) {
  try {
    await permissionApi.deletePermission(row.code)
    message.success(`权限「${row.name}」已删除`)
    loadData()
  } catch {
    // 拦截器已提示
  }
}

onMounted(loadData)
</script>

<template>
  <n-card :bordered="false" title="权限管理">
    <template #header-extra>
      <n-space>
        <n-button size="small" quaternary @click="loadData">
          <template #icon
            ><n-icon><RefreshOutline /></n-icon
          ></template>
          刷新
        </n-button>
        <n-button v-if="canCreate" size="small" type="primary" @click="openCreate">
          <template #icon
            ><n-icon><AddOutline /></n-icon
          ></template>
          新建权限
        </n-button>
      </n-space>
    </template>
    <n-data-table
      :loading="loading"
      :columns="columns"
      :data="rows"
      :row-key="(row: PermissionVO) => row.code"
      :pagination="{ pageSize: 10 }"
      :scroll-x="1000"
    />
  </n-card>

  <n-modal
    v-model:show="editVisible"
    preset="card"
    :title="isEdit ? '编辑权限' : '新建权限'"
    style="width: 520px; max-width: calc(100vw - 32px)"
    :mask-closable="false"
  >
    <n-form
      ref="editFormRef"
      :model="editModel"
      :rules="editRules"
      label-placement="left"
      label-width="80"
    >
      <n-form-item label="权限编码" path="code">
        <n-input v-model:value="editModel.code" placeholder="如 order:create" />
      </n-form-item>
      <n-form-item label="权限名称" path="name">
        <n-input v-model:value="editModel.name" placeholder="如 订单创建" />
      </n-form-item>
      <n-form-item label="类型" path="type">
        <n-select v-model:value="editModel.type" :options="typeOptions" />
      </n-form-item>
      <n-form-item label="排序" path="sort">
        <n-input-number v-model:value="editModel.sort" :min="0" :max="9999" style="width: 160px" />
      </n-form-item>
      <n-form-item label="状态" path="status">
        <n-switch v-model:value="editModel.status">
          <template #checked>启用</template>
          <template #unchecked>禁用</template>
        </n-switch>
        <span style="margin-left: 12px; font-size: 12px; color: #999"
          >禁用后所有用户的该权限立即失效</span
        >
      </n-form-item>
      <n-form-item label="备注" path="remark">
        <n-input v-model:value="editModel.remark" type="textarea" :rows="2" placeholder="备注" />
      </n-form-item>
    </n-form>
    <template #footer>
      <n-space justify="end">
        <n-button @click="editVisible = false">取消</n-button>
        <n-button type="primary" :loading="editLoading" @click="submitEdit">保存</n-button>
      </n-space>
    </template>
  </n-modal>
</template>
