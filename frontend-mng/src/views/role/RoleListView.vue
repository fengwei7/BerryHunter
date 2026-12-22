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
  NSpace,
  NSwitch,
  NTag,
  NTooltip,
  NTransfer,
  useMessage,
} from 'naive-ui'
import { AddOutline, RefreshOutline } from '@vicons/ionicons5'
import * as roleApi from '@/api/role'
import * as permissionApi from '@/api/permission'
import type { PermissionVO, RoleVO } from '@/api/types'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const message = useMessage()

const loading = ref(false)
const rows = ref<RoleVO[]>([])
const allPermissions = ref<PermissionVO[]>([])

const canCreate = computed(() => auth.hasPermission('role:create'))
const canUpdate = computed(() => auth.hasPermission('role:update'))
const canDelete = computed(() => auth.hasPermission('role:delete'))

const BUILTIN_ROLES = ['admin', 'user']

async function loadData() {
  loading.value = true
  try {
    rows.value = await roleApi.listRoles()
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

async function loadPermissions() {
  try {
    allPermissions.value = await permissionApi.listPermissions()
  } catch {
    // 拦截器已提示
  }
}

const columns = computed<DataTableColumns<RoleVO>>(() => [
  {
    title: '角色编码',
    key: 'code',
    width: 140,
    render: (row) =>
      h(
        NSpace,
        { size: 6, align: 'center' },
        {
          default: () => [
            h('span', null, row.code),
            BUILTIN_ROLES.includes(row.code)
              ? h(
                  NTag,
                  { size: 'small', type: 'warning', bordered: false },
                  { default: () => '内置' },
                )
              : null,
          ],
        },
      ),
  },
  { title: '角色名称', key: 'name', width: 140 },
  {
    title: '权限',
    key: 'permissions',
    minWidth: 260,
    render: (row) =>
      row.permissions.length
        ? h(
            NTooltip,
            {},
            {
              trigger: () =>
                h(
                  NSpace,
                  { size: 4 },
                  {
                    default: () => [
                      ...row.permissions
                        .slice(0, 3)
                        .map((code) =>
                          h(NTag, { size: 'small', bordered: false }, { default: () => code }),
                        ),
                      row.permissions.length > 3
                        ? h(
                            NTag,
                            { size: 'small', type: 'info', bordered: false },
                            { default: () => `+${row.permissions.length - 3}` },
                          )
                        : null,
                    ],
                  },
                ),
              default: () => row.permissions.join('、'),
            },
          )
        : h('span', { style: 'color:#999' }, '无'),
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
        const builtin = BUILTIN_ROLES.includes(row.code)
        buttons.push(
          h(
            NPopconfirm,
            { onPositiveClick: () => handleDelete(row) },
            {
              trigger: () =>
                h(
                  NTooltip,
                  { disabled: !builtin },
                  {
                    trigger: () =>
                      h(
                        NButton,
                        { size: 'small', quaternary: true, type: 'error', disabled: builtin },
                        { default: () => '删除' },
                      ),
                    default: () => '内置角色不允许删除',
                  },
                ),
              default: () => `确定删除角色「${row.name}」吗？拥有该角色的用户将失去对应权限。`,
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
  sort: 0 as number | null,
  status: true,
  remark: '',
})
const selectedPermissions = ref<string[]>([])

const permissionOptions = computed(() =>
  allPermissions.value.map((p) => ({ label: `${p.name}（${p.code}）`, value: p.code })),
)

const editRules: FormRules = {
  code: [
    { required: true, message: '请输入角色编码', trigger: ['input', 'blur'] },
    { max: 64, message: '角色编码长度不能超过64', trigger: ['input', 'blur'] },
    {
      pattern: /^[a-zA-Z][a-zA-Z0-9_-]*$/,
      message: '以字母开头，仅含字母、数字、下划线或中划线',
      trigger: ['input', 'blur'],
    },
  ],
  name: [
    { required: true, message: '请输入角色名称', trigger: ['input', 'blur'] },
    { max: 64, message: '角色名称长度不能超过64', trigger: ['input', 'blur'] },
  ],
  remark: [{ max: 500, message: '备注长度不能超过500', trigger: ['input', 'blur'] }],
}

async function openCreate() {
  isEdit.value = false
  originalCode.value = ''
  editModel.code = ''
  editModel.name = ''
  editModel.sort = 0
  editModel.status = true
  editModel.remark = ''
  selectedPermissions.value = []
  try {
    await loadPermissions()
    editVisible.value = true
  } catch {
    // 拦截器已提示
  }
}

async function openEdit(row: RoleVO) {
  isEdit.value = true
  originalCode.value = row.code
  editModel.code = row.code
  editModel.name = row.name
  editModel.sort = row.sort ?? 0
  editModel.status = row.status === 1
  editModel.remark = row.remark || ''
  selectedPermissions.value = [...row.permissions]
  try {
    await loadPermissions()
    editVisible.value = true
  } catch {
    // 拦截器已提示
  }
}

const codeDisabled = computed(() => isEdit.value && BUILTIN_ROLES.includes(originalCode.value))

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
    sort: editModel.sort,
    status: editModel.status ? 1 : 0,
    remark: editModel.remark || null,
    permissionCodes: selectedPermissions.value,
  }
  try {
    if (isEdit.value) {
      await roleApi.updateRole(originalCode.value, dto)
      message.success('角色已更新')
    } else {
      await roleApi.createRole(dto)
      message.success('角色已创建')
    }
    editVisible.value = false
    loadData()
  } catch {
    // 拦截器已提示
  } finally {
    editLoading.value = false
  }
}

async function handleDelete(row: RoleVO) {
  try {
    await roleApi.deleteRole(row.code)
    message.success(`角色「${row.name}」已删除`)
    loadData()
  } catch {
    // 拦截器已提示
  }
}

onMounted(loadData)
</script>

<template>
  <n-card :bordered="false" title="角色管理">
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
          新建角色
        </n-button>
      </n-space>
    </template>
    <n-data-table
      :loading="loading"
      :columns="columns"
      :data="rows"
      :row-key="(row: RoleVO) => row.code"
      :pagination="{ pageSize: 10 }"
      :scroll-x="1000"
    />
  </n-card>

  <n-modal
    v-model:show="editVisible"
    preset="card"
    :title="isEdit ? '编辑角色' : '新建角色'"
    style="width: 680px; max-width: calc(100vw - 32px)"
    :mask-closable="false"
  >
    <n-form
      ref="editFormRef"
      :model="editModel"
      :rules="editRules"
      label-placement="left"
      label-width="80"
    >
      <n-form-item label="角色编码" path="code">
        <n-input v-model:value="editModel.code" :disabled="codeDisabled" placeholder="如 editor" />
      </n-form-item>
      <n-form-item label="角色名称" path="name">
        <n-input v-model:value="editModel.name" placeholder="如 编辑" />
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
          >禁用后该角色的权限立即失效</span
        >
      </n-form-item>
      <n-form-item label="备注" path="remark">
        <n-input v-model:value="editModel.remark" type="textarea" :rows="2" placeholder="备注" />
      </n-form-item>
      <n-form-item label="权限绑定">
        <n-transfer
          v-model:value="selectedPermissions"
          :options="permissionOptions"
          source-filterable
          target-filterable
          style="width: 100%"
        />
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
