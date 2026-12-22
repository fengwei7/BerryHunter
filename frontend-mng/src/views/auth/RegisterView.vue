<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import type { FormInst, FormItemRule, FormRules } from 'naive-ui'
import { NButton, NCard, NForm, NFormItem, NIcon, NInput, useMessage } from 'naive-ui'
import { ShieldCheckmarkOutline } from '@vicons/ionicons5'
import * as authApi from '@/api/auth'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()
const message = useMessage()

const formRef = ref<FormInst | null>(null)
const loading = ref(false)
const model = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  nickname: '',
  email: '',
  phone: '',
})

const rules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: ['input', 'blur'] },
    {
      pattern: /^[a-zA-Z0-9_]{4,20}$/,
      message: '用户名必须是4-20位字母、数字或下划线',
      trigger: ['input', 'blur'],
    },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: ['input', 'blur'] },
    { min: 6, max: 20, message: '密码长度必须在6-20位之间', trigger: ['input', 'blur'] },
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: ['input', 'blur'] },
    {
      validator: (_rule: FormItemRule, value: string) => value === model.password,
      message: '两次输入的密码不一致',
      trigger: ['input', 'blur'],
    },
  ],
  nickname: [{ max: 64, message: '昵称长度不能超过64位', trigger: ['input', 'blur'] }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: ['input', 'blur'] }],
  phone: [
    {
      pattern: /^1[3-9]\d{9}$/,
      message: '手机号格式不正确',
      trigger: ['input', 'blur'],
    },
  ],
}

async function handleSubmit() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  loading.value = true
  try {
    await authApi.register({
      username: model.username,
      password: model.password,
      nickname: model.nickname || undefined,
      email: model.email || undefined,
      phone: model.phone || undefined,
    })
    // 注册成功后自动登录，减少一次操作
    await auth.login({ username: model.username, password: model.password })
    message.success('注册成功，已自动登录')
    router.push('/')
  } catch {
    // 错误消息已由 http 拦截器统一提示
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-page">
    <n-card class="auth-card" :bordered="false">
      <div class="auth-header">
        <n-icon size="40" color="#18a058"><ShieldCheckmarkOutline /></n-icon>
        <h1 class="auth-title">创建账号</h1>
        <p class="auth-subtitle">注册 Fullstack Admin</p>
      </div>
      <n-form
        ref="formRef"
        :model="model"
        :rules="rules"
        size="large"
        @submit.prevent="handleSubmit"
      >
        <n-form-item path="username" label="用户名">
          <n-input
            v-model:value="model.username"
            placeholder="4-20位字母、数字或下划线"
            clearable
          />
        </n-form-item>
        <n-form-item path="password" label="密码">
          <n-input
            v-model:value="model.password"
            type="password"
            show-password-on="click"
            placeholder="6-20位"
          />
        </n-form-item>
        <n-form-item path="confirmPassword" label="确认密码">
          <n-input
            v-model:value="model.confirmPassword"
            type="password"
            show-password-on="click"
            placeholder="再次输入密码"
          />
        </n-form-item>
        <n-form-item path="nickname" label="昵称">
          <n-input v-model:value="model.nickname" placeholder="选填，默认与用户名相同" clearable />
        </n-form-item>
        <n-form-item path="email" label="邮箱">
          <n-input v-model:value="model.email" placeholder="选填" clearable />
        </n-form-item>
        <n-form-item path="phone" label="手机号">
          <n-input v-model:value="model.phone" placeholder="选填" clearable />
        </n-form-item>
        <n-button type="primary" size="large" block :loading="loading" attr-type="submit">
          注 册
        </n-button>
      </n-form>
      <div class="auth-footer">
        已有账号？
        <router-link to="/login">去登录</router-link>
      </div>
    </n-card>
  </div>
</template>

<style>
@import './auth.css';
</style>

<style scoped>
.auth-page {
  padding: 24px 0;
}
.auth-card {
  width: 440px;
}
.auth-header {
  margin-bottom: 20px;
}
</style>
