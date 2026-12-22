<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import type { FormInst, FormRules } from 'naive-ui'
import { NButton, NCard, NForm, NFormItem, NIcon, NInput, useMessage } from 'naive-ui'
import { LockClosedOutline, PersonOutline, ShieldCheckmarkOutline } from '@vicons/ionicons5'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const message = useMessage()

const formRef = ref<FormInst | null>(null)
const loading = ref(false)
const model = reactive({
  username: '',
  password: '',
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: ['input', 'blur'] }],
  password: [{ required: true, message: '请输入密码', trigger: ['input', 'blur'] }],
}

async function handleSubmit() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  loading.value = true
  try {
    await auth.login({ username: model.username, password: model.password })
    message.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    router.push(redirect)
  } catch {
    // 错误消息已由 http 拦截器统一提示（含防爆破锁定提示）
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
        <h1 class="auth-title">Fullstack Admin</h1>
        <p class="auth-subtitle">登录以继续</p>
      </div>
      <n-form
        ref="formRef"
        :model="model"
        :rules="rules"
        size="large"
        @submit.prevent="handleSubmit"
      >
        <n-form-item path="username" :show-label="false">
          <n-input v-model:value="model.username" placeholder="用户名" clearable>
            <template #prefix><n-icon :component="PersonOutline" /></template>
          </n-input>
        </n-form-item>
        <n-form-item path="password" :show-label="false">
          <n-input
            v-model:value="model.password"
            type="password"
            show-password-on="click"
            placeholder="密码"
            @keyup.enter="handleSubmit"
          >
            <template #prefix><n-icon :component="LockClosedOutline" /></template>
          </n-input>
        </n-form-item>
        <n-button type="primary" size="large" block :loading="loading" attr-type="submit">
          登 录
        </n-button>
      </n-form>
      <div class="auth-footer">
        还没有账号？
        <router-link to="/register">立即注册</router-link>
      </div>
    </n-card>
  </div>
</template>

<style>
@import './auth.css';
</style>

<style scoped>
.auth-card {
  width: 400px;
}
.auth-header {
  margin-bottom: 24px;
}
</style>
