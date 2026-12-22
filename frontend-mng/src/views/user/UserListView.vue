<script setup lang="ts">
import type { VNode } from 'vue'
import { computed, h, onMounted, reactive, ref } from 'vue'
import type { DataTableColumns, FormInst, FormRules } from 'naive-ui'
import {
  NButton,
  NCard,
  NCheckbox,
  NCheckboxGroup,
  NDataTable,
  NForm,
  NFormItem,
  NIcon,
  NInput,
  NModal,
  NPopconfirm,
  NRadioButton,
  NRadioGroup,
  NSpace,
  NSwitch,
  NTag,
  NTooltip,
  useMessage,
} from 'naive-ui'
import { AddOutline, RefreshOutline } from '@vicons/ionicons5'
import * as userApi from '@/api/user'
import * as roleApi from '@/api/role'
import type { RegisterDTO, RoleVO, UserVO } from '@/api/types'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const message = useMessage()

const loading = ref(false)
const rows = ref<UserVO[]>([])
const page = ref(1)
const pageSize = ref(10)
const itemCount = ref(0)

const canCreate = computed(() => auth.hasPermission('user:create'))
const canUpdate = computed(() => auth.hasPermission('user:update'))
const canAssign = computed(() => auth.hasPermission('user:assign'))
const canDelete = computed(() => auth.hasPermission('user:delete'))

let currentController: AbortController | null = null

async function loadData() {
  currentController?.abort()
  currentController = new AbortController()
  loading.value = true
  try {
    const result = await userApi.listUsers(page.value, pageSize.value, currentController.signal)
    rows.value = result.records
    itemCount.value = result.total
  } catch {
    // 拦截器已提示；取消错误静默处理
  } finally {
    loading.value = false
    currentController = null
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

const columns = computed<DataTableColumns<UserVO>>(() => [
  { title: '用户名', key: 'username', minWidth: 110 },
  { title: '昵称', key: 'nickname', minWidth: 110, render: (row) => row.nickname || '-' },
  {
    title: '用户编码',
    key: 'code',
    minWidth: 150,
    ellipsis: { tooltip: true },
  },
  {
    title: '邮箱',
    key: 'email',
    minWidth: 160,
    ellipsis: { tooltip: true },
    render: (row) => row.email || '-',
  },
  { title: '手机号', key: 'phone', minWidth: 120, render: (row) => row.phone || '-' },
  {
    title: '角色',
    key: 'roles',
    minWidth: 140,
    render: (row) => {
      const roles = row.roles ?? []
      return roles.length
        ? h(
            NSpace,
            { size: 4 },
            {
              default: () =>
                roles.map((code) =>
                  h(
                    NTag,
                    {
                      size: 'small',
                      type: code === 'admin' ? 'success' : 'default',
                      bordered: false,
                    },
                    { default: () => code },
                  ),
                ),
            },
          )
        : h('span', { style: 'color:#999' }, '无')
    },
  },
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
    width: 200,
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
      if (canAssign.value) {
        buttons.push(
          h(
            NButton,
            { size: 'small', quaternary: true, type: 'info', onClick: () => openAssign(row) },
            { default: () => '分配角色' },
          ),
        )
      }
      if (canDelete.value) {
        const isSelf = row.code === auth.user?.code
        buttons.push(
          h(
            NPopconfirm,
            { onPositiveClick: () => handleDelete(row) },
            {
              trigger: () =>
                h(
                  NTooltip,
                  { disabled: !isSelf },
                  {
                    trigger: () =>
                      h(
                        NButton,
                        { size: 'small', quaternary: true, type: 'error', disabled: isSelf },
                        { default: () => '删除' },
                      ),
                    default: () => '不能删除当前登录账号',
                  },
                ),
              default: () => `确定删除用户「${row.username}」吗？删除后其会话立即失效。`,
            },
          ),
        )
      }
      return h(NSpace, { size: 4 }, { default: () => buttons })
    },
  },
])

// ---------- 编辑 ----------
const editVisible = ref(false)
const editLoading = ref(false)
const editFormRef = ref<FormInst | null>(null)
const editingCode = ref('')
const editModel = reactive({
  nickname: '',
  email: '',
  phone: '',
  avatar: '',
  gender: 0,
  remark: '',
  status: true,
})

const editRules: FormRules = {
  nickname: [{ max: 64, message: '昵称长度不能超过64位', trigger: ['input', 'blur'] }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: ['input', 'blur'] }],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: ['input', 'blur'] }],
  avatar: [{ max: 255, message: '头像地址长度不能超过255位', trigger: ['input', 'blur'] }],
  remark: [{ max: 500, message: '备注长度不能超过500位', trigger: ['input', 'blur'] }],
}

function openEdit(row: UserVO) {
  editingCode.value = row.code
  editModel.nickname = row.nickname || ''
  editModel.email = row.email || ''
  editModel.phone = row.phone || ''
  editModel.avatar = row.avatar || ''
  editModel.gender = row.gender ?? 0
  editModel.remark = row.remark || ''
  editModel.status = row.status === 1
  editVisible.value = true
}

async function submitEdit() {
  try {
    await editFormRef.value?.validate()
  } catch {
    return
  }
  editLoading.value = true
  try {
    await userApi.updateUser(editingCode.value, {
      nickname: editModel.nickname || null,
      email: editModel.email || null,
      phone: editModel.phone || null,
      avatar: editModel.avatar || null,
      gender: editModel.gender,
      remark: editModel.remark || null,
      status: editModel.status ? 1 : 0,
    })
    message.success('用户已更新')
    editVisible.value = false
    loadData()
  } catch {
    // 拦截器已提示
  } finally {
    editLoading.value = false
  }
}

// ---------- 分配角色 ----------
const assignVisible = ref(false)
const assignLoading = ref(false)
const assignTarget = ref<UserVO | null>(null)
const allRoles = ref<RoleVO[]>([])
const checkedRoles = ref<string[]>([])

async function openAssign(row: UserVO) {
  assignTarget.value = row
  checkedRoles.value = [...(row.roles ?? [])]
  try {
    allRoles.value = await roleApi.listRoles()
    assignVisible.value = true
  } catch {
    // 拦截器已提示
  }
}

async function submitAssign() {
  if (!assignTarget.value) return
  if (checkedRoles.value.length === 0) {
    message.warning('至少选择一个角色')
    return
  }
  assignLoading.value = true
  try {
    await userApi.assignRoles(assignTarget.value.code, { roleCodes: checkedRoles.value })
    message.success('角色已分配')
    assignVisible.value = false
    loadData()
  } catch {
    // 拦截器已提示
  } finally {
    assignLoading.value = false
  }
}

// ---------- 删除 ----------
async function handleDelete(row: UserVO) {
  try {
    await userApi.deleteUser(row.code)
    message.success(`用户「${row.username}」已删除`)
    loadData()
  } catch {
    // 拦截器已提示
  }
}

// ---------- 创建用户 ----------
const createVisible = ref(false)
const createLoading = ref(false)
const createFormRef = ref<FormInst | null>(null)
const createModel = reactive({
  username: '',
  password: '',
  nickname: '',
  email: '',
  phone: '',
})

const createRules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: ['input', 'blur'] },
    {
      pattern: /^[a-zA-Z0-9_]{4,20}$/,
      message: '4-20位字母、数字或下划线',
      trigger: ['input', 'blur'],
    },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: ['input', 'blur'] },
    { min: 6, max: 20, message: '密码长度6-20位', trigger: ['input', 'blur'] },
  ],
  nickname: [{ max: 64, message: '昵称长度不能超过64位', trigger: ['input', 'blur'] }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: ['input', 'blur'] }],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: ['input', 'blur'] }],
}

function openCreate() {
  createModel.username = ''
  createModel.password = ''
  createModel.nickname = ''
  createModel.email = ''
  createModel.phone = ''
  createVisible.value = true
}

async function submitCreate() {
  try {
    await createFormRef.value?.validate()
  } catch {
    return
  }
  createLoading.value = true
  const dto: RegisterDTO = {
    username: createModel.username,
    password: createModel.password,
    nickname: createModel.nickname || undefined,
    email: createModel.email || undefined,
    phone: createModel.phone || undefined,
  }
  try {
    await userApi.createUser(dto)
    message.success('用户已创建')
    createVisible.value = false
    loadData()
  } catch {
    // 拦截器已提示
  } finally {
    createLoading.value = false
  }
}

onMounted(loadData)
</script>

<template>
  <n-card :bordered="false" title="用户管理">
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
          新建用户
        </n-button>
      </n-space>
    </template>
    <n-data-table
      remote
      :loading="loading"
      :columns="columns"
      :data="rows"
      :row-key="(row: UserVO) => row.code"
      :pagination="{
        page: page,
        pageSize: pageSize,
        itemCount: itemCount,
        showSizePicker: true,
        pageSizes: [10, 20, 50],
        prefix: (info: { itemCount?: number }) => `共 ${info.itemCount ?? 0} 条`,
      }"
      :scroll-x="1200"
      @update:page="handlePageChange"
      @update:page-size="handlePageSizeChange"
    />
  </n-card>

  <!-- 编辑用户 -->
  <n-modal
    v-model:show="editVisible"
    preset="card"
    title="编辑用户"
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
      <n-form-item label="昵称" path="nickname">
        <n-input v-model:value="editModel.nickname" placeholder="昵称" clearable />
      </n-form-item>
      <n-form-item label="邮箱" path="email">
        <n-input v-model:value="editModel.email" placeholder="邮箱" clearable />
      </n-form-item>
      <n-form-item label="手机号" path="phone">
        <n-input v-model:value="editModel.phone" placeholder="手机号" clearable />
      </n-form-item>
      <n-form-item label="头像地址" path="avatar">
        <n-input v-model:value="editModel.avatar" placeholder="头像图片 URL" clearable />
      </n-form-item>
      <n-form-item label="性别" path="gender">
        <n-radio-group v-model:value="editModel.gender">
          <n-radio-button :value="0">未知</n-radio-button>
          <n-radio-button :value="1">男</n-radio-button>
          <n-radio-button :value="2">女</n-radio-button>
        </n-radio-group>
      </n-form-item>
      <n-form-item label="备注" path="remark">
        <n-input v-model:value="editModel.remark" type="textarea" :rows="2" placeholder="备注" />
      </n-form-item>
      <n-form-item label="状态" path="status">
        <n-switch v-model:value="editModel.status">
          <template #checked>启用</template>
          <template #unchecked>禁用</template>
        </n-switch>
        <span style="margin-left: 12px; font-size: 12px; color: #999"
          >禁用后该用户立即被踢下线</span
        >
      </n-form-item>
    </n-form>
    <template #footer>
      <n-space justify="end">
        <n-button @click="editVisible = false">取消</n-button>
        <n-button type="primary" :loading="editLoading" @click="submitEdit">保存</n-button>
      </n-space>
    </template>
  </n-modal>

  <!-- 分配角色 -->
  <n-modal
    v-model:show="assignVisible"
    preset="card"
    :title="`分配角色 - ${assignTarget?.username ?? ''}`"
    style="width: 440px; max-width: calc(100vw - 32px)"
    :mask-closable="false"
  >
    <n-checkbox-group v-model:value="checkedRoles">
      <n-space vertical>
        <n-checkbox
          v-for="role in allRoles"
          :key="role.code"
          :value="role.code"
          :label="`${role.name}（${role.code}）`"
        />
      </n-space>
    </n-checkbox-group>
    <p style="font-size: 12px; color: #999; margin-top: 12px">
      提交后将替换该用户的全部角色；授予 admin 角色即拥有全部管理权限，请谨慎操作。
    </p>
    <template #footer>
      <n-space justify="end">
        <n-button @click="assignVisible = false">取消</n-button>
        <n-button type="primary" :loading="assignLoading" @click="submitAssign">确定</n-button>
      </n-space>
    </template>
  </n-modal>

  <!-- 创建用户 -->
  <n-modal
    v-model:show="createVisible"
    preset="card"
    title="新建用户"
    style="width: 520px; max-width: calc(100vw - 32px)"
    :mask-closable="false"
  >
    <n-form
      ref="createFormRef"
      :model="createModel"
      :rules="createRules"
      label-placement="left"
      label-width="80"
    >
      <n-form-item label="用户名" path="username">
        <n-input
          v-model:value="createModel.username"
          placeholder="4-20位字母、数字或下划线"
          clearable
        />
      </n-form-item>
      <n-form-item label="密码" path="password">
        <n-input
          v-model:value="createModel.password"
          type="password"
          placeholder="6-20位密码"
          clearable
        />
      </n-form-item>
      <n-form-item label="昵称" path="nickname">
        <n-input v-model:value="createModel.nickname" placeholder="昵称（可选）" clearable />
      </n-form-item>
      <n-form-item label="邮箱" path="email">
        <n-input v-model:value="createModel.email" placeholder="邮箱（可选）" clearable />
      </n-form-item>
      <n-form-item label="手机号" path="phone">
        <n-input v-model:value="createModel.phone" placeholder="手机号（可选）" clearable />
      </n-form-item>
    </n-form>
    <template #footer>
      <n-space justify="end">
        <n-button @click="createVisible = false">取消</n-button>
        <n-button type="primary" :loading="createLoading" @click="submitCreate">创建</n-button>
      </n-space>
    </template>
  </n-modal>
</template>
