<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { FormInst, FormItemRule, FormRules } from 'naive-ui'
import {
  NAvatar,
  NButton,
  NCard,
  NDescriptions,
  NDescriptionsItem,
  NForm,
  NFormItem,
  NInput,
  NRadioButton,
  NRadioGroup,
  NSpace,
  NTag,
  useMessage,
} from 'naive-ui'
import * as authApi from '@/api/auth'
import * as userApi from '@/api/user'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
const message = useMessage()

// ---------- 基本资料 ----------
const profileFormRef = ref<FormInst | null>(null)
const profileLoading = ref(false)
const profileModel = reactive({
  nickname: '',
  email: '',
  phone: '',
  avatar: '',
  gender: 0,
  remark: '',
})

const profileRules: FormRules = {
  nickname: [{ max: 64, message: '昵称长度不能超过64位', trigger: ['input', 'blur'] }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: ['input', 'blur'] }],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: ['input', 'blur'] }],
  avatar: [{ max: 255, message: '头像地址长度不能超过255位', trigger: ['input', 'blur'] }],
  remark: [{ max: 500, message: '备注长度不能超过500位', trigger: ['input', 'blur'] }],
}

function fillProfile() {
  const u = auth.user
  if (!u) return
  profileModel.nickname = u.nickname || ''
  profileModel.email = u.email || ''
  profileModel.phone = u.phone || ''
  profileModel.avatar = u.avatar || ''
  profileModel.gender = u.gender ?? 0
  profileModel.remark = u.remark || ''
}

async function submitProfile() {
  try {
    await profileFormRef.value?.validate()
  } catch {
    return
  }
  profileLoading.value = true
  try {
    await userApi.updateProfile({
      nickname: profileModel.nickname || null,
      email: profileModel.email || null,
      phone: profileModel.phone || null,
      avatar: profileModel.avatar || null,
      gender: profileModel.gender,
      remark: profileModel.remark || null,
    })
    await auth.loadInfo()
    message.success('资料已更新')
  } catch {
    // 拦截器已提示
  } finally {
    profileLoading.value = false
  }
}

// ---------- 修改密码 ----------
const passwordFormRef = ref<FormInst | null>(null)
const passwordLoading = ref(false)
const passwordModel = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: '',
})

const passwordRules: FormRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: ['input', 'blur'] }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: ['input', 'blur'] },
    { min: 6, max: 20, message: '密码长度必须在6-20位之间', trigger: ['input', 'blur'] },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: ['input', 'blur'] },
    {
      validator: (_rule: FormItemRule, value: string) => value === passwordModel.newPassword,
      message: '两次输入的密码不一致',
      trigger: ['input', 'blur'],
    },
  ],
}

async function submitPassword() {
  try {
    await passwordFormRef.value?.validate()
  } catch {
    return
  }
  passwordLoading.value = true
  try {
    await authApi.changePassword({
      oldPassword: passwordModel.oldPassword,
      newPassword: passwordModel.newPassword,
    })
    message.success('密码已修改，请重新登录')
    // 后端已失效全部会话，清理本地并跳转登录
    auth.clearSession()
    router.push('/login')
  } catch {
    // 拦截器已提示
  } finally {
    passwordLoading.value = false
  }
}

onMounted(fillProfile)
</script>

<template>
  <n-space vertical :size="16">
    <n-card :bordered="false" title="账号信息">
      <n-space align="center" :size="20">
        <n-avatar round :size="64" :src="auth.user?.avatar || undefined">
          {{ (auth.user?.nickname || auth.user?.username || '?').slice(0, 1) }}
        </n-avatar>
        <n-descriptions :column="3" label-placement="left">
          <n-descriptions-item label="用户名">{{ auth.user?.username }}</n-descriptions-item>
          <n-descriptions-item label="用户编码">{{ auth.user?.code }}</n-descriptions-item>
          <n-descriptions-item label="注册时间">{{
            auth.user?.createTime || '-'
          }}</n-descriptions-item>
          <n-descriptions-item label="角色">
            <n-space :size="4">
              <n-tag
                v-for="role in auth.user?.roles ?? []"
                :key="role"
                size="small"
                :type="role === 'admin' ? 'success' : 'default'"
                :bordered="false"
              >
                {{ role }}
              </n-tag>
              <span v-if="!auth.user?.roles?.length" style="color: #999">无</span>
            </n-space>
          </n-descriptions-item>
          <n-descriptions-item label="权限数">{{
            auth.user?.permissions?.length ?? 0
          }}</n-descriptions-item>
        </n-descriptions>
      </n-space>
    </n-card>

    <n-card :bordered="false" title="基本资料">
      <n-form
        ref="profileFormRef"
        :model="profileModel"
        :rules="profileRules"
        label-placement="left"
        label-width="80"
        style="max-width: 560px"
      >
        <n-form-item label="昵称" path="nickname">
          <n-input v-model:value="profileModel.nickname" placeholder="昵称" clearable />
        </n-form-item>
        <n-form-item label="邮箱" path="email">
          <n-input v-model:value="profileModel.email" placeholder="邮箱" clearable />
        </n-form-item>
        <n-form-item label="手机号" path="phone">
          <n-input v-model:value="profileModel.phone" placeholder="手机号" clearable />
        </n-form-item>
        <n-form-item label="头像地址" path="avatar">
          <n-input v-model:value="profileModel.avatar" placeholder="头像图片 URL" clearable />
        </n-form-item>
        <n-form-item label="性别" path="gender">
          <n-radio-group v-model:value="profileModel.gender">
            <n-radio-button :value="0">未知</n-radio-button>
            <n-radio-button :value="1">男</n-radio-button>
            <n-radio-button :value="2">女</n-radio-button>
          </n-radio-group>
        </n-form-item>
        <n-form-item label="备注" path="remark">
          <n-input
            v-model:value="profileModel.remark"
            type="textarea"
            :rows="2"
            placeholder="备注"
          />
        </n-form-item>
        <n-form-item label=" ">
          <n-button type="primary" :loading="profileLoading" @click="submitProfile"
            >保存资料</n-button
          >
        </n-form-item>
      </n-form>
    </n-card>

    <n-card :bordered="false" title="修改密码">
      <n-form
        ref="passwordFormRef"
        :model="passwordModel"
        :rules="passwordRules"
        label-placement="left"
        label-width="80"
        style="max-width: 560px"
      >
        <n-form-item label="原密码" path="oldPassword">
          <n-input
            v-model:value="passwordModel.oldPassword"
            type="password"
            show-password-on="click"
            placeholder="原密码"
          />
        </n-form-item>
        <n-form-item label="新密码" path="newPassword">
          <n-input
            v-model:value="passwordModel.newPassword"
            type="password"
            show-password-on="click"
            placeholder="6-20位"
          />
        </n-form-item>
        <n-form-item label="确认密码" path="confirmPassword">
          <n-input
            v-model:value="passwordModel.confirmPassword"
            type="password"
            show-password-on="click"
            placeholder="再次输入新密码"
          />
        </n-form-item>
        <n-form-item label=" ">
          <n-space align="center">
            <n-button type="warning" :loading="passwordLoading" @click="submitPassword"
              >修改密码</n-button
            >
            <span style="font-size: 12px; color: #999">修改成功后所有会话失效，需重新登录</span>
          </n-space>
        </n-form-item>
      </n-form>
    </n-card>
  </n-space>
</template>
