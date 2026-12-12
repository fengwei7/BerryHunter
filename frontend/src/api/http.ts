import axios from 'axios'
import { createDiscreteApi } from 'naive-ui'
import type { Result } from './types'

const TOKEN_KEY = 'auth_token'

export function getToken(): string | null {
  return localStorage.getItem(TOKEN_KEY)
}

export function setToken(token: string): void {
  localStorage.setItem(TOKEN_KEY, token)
}

export function clearToken(): void {
  localStorage.removeItem(TOKEN_KEY)
}

/** 组件外使用的消息提示（拦截器中） */
const { message } = createDiscreteApi(['message'])

export class ApiError extends Error {
  code: number
  constructor(code: number, msg: string) {
    super(msg)
    this.code = code
  }
}

const http = axios.create({
  baseURL: '/api',
  timeout: 15000,
})

http.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    // 与后端 sa-token.token-name 配置一致
    config.headers['Token'] = token
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const result = response.data as Result<unknown>
    if (result.code === 200) {
      return response
    }
    if (result.code === 401) {
      clearToken()
      message.error(result.message || '未登录或登录已过期')
      const currentPath = window.location.pathname
      if (!currentPath.startsWith('/login')) {
        const redirect = encodeURIComponent(window.location.pathname + window.location.search)
        window.location.replace(`/login?redirect=${redirect}`)
      }
      return Promise.reject(new ApiError(401, result.message))
    }
    message.error(result.message || '请求失败')
    return Promise.reject(new ApiError(result.code, result.message))
  },
  (error) => {
    if (axios.isCancel(error)) {
      return Promise.reject(error)
    }
    if (error.response) {
      const status = error.response.status
      const body = error.response.data as Result<unknown> | undefined
      if (status === 401 || body?.code === 401) {
        clearToken()
        const currentPath = window.location.pathname
        if (!currentPath.startsWith('/login')) {
          const redirect = encodeURIComponent(window.location.pathname + window.location.search)
          window.location.replace(`/login?redirect=${redirect}`)
        }
      } else {
        message.error(body?.message || `请求失败（${status}）`)
      }
      return Promise.reject(new ApiError(body?.code ?? status, body?.message ?? '请求失败'))
    }
    message.error('网络异常，请检查后端服务是否启动')
    return Promise.reject(new ApiError(-1, '网络异常'))
  },
)

/** 解包 Result.data */
export async function unwrap<T>(promise: Promise<{ data: Result<T> }>): Promise<T> {
  const response = await promise
  return response.data.data
}

export default http
