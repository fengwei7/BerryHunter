# 前端接口对接文档

## 一、接口基地址

```
http://localhost:8080
```

## 二、Token 传递方式

后端使用 Sa-Token 鉴权，登录成功后返回 token 字符串。

**所有需要登录的接口**，请在请求头中添加：

```http
satoken: <token值>
```

> 注意：不是 `Authorization: Bearer xxx`，而是直接传 `satoken` 请求头。

## 三、通用响应格式

```json
{
  "code": 200,
  "message": "success",
  "data": {},
  "timestamp": 1700000000000
}
```

## 四、鉴权错误码

| 状态码 | 含义 | 处理建议 |
|--------|------|----------|
| 401 | 未登录或登录已过期 | 清除本地 token，跳转登录页 |
| 403 | 无权限访问 | 提示用户权限不足，可跳转 403 页面 |
| 400 | 请求参数错误 | 根据 message 提示用户 |
| 409 | 数据冲突 | 提示用户数据已被占用或修改 |
| 500 | 服务器内部错误 | 记录日志，提示用户稍后重试 |

## 五、核心接口说明

### 5.1 登录

```http
POST /api/auth/login
Content-Type: application/json

{
  "username": "admin001",
  "password": "123456"
}
```

**响应 data**：token 字符串

```json
"eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9..."
```

### 5.2 注册

```http
POST /api/auth/register
Content-Type: application/json

{
  "username": "testuser",
  "password": "123456",
  "nickname": "测试用户",
  "email": "test@example.com",
  "phone": "13800138001"
}
```

**响应 data**：UserVO（包含系统自动生成的 `code`、默认分配的 `roles` 和 `permissions`）

> 新注册用户自动获得 `user` 角色和基础权限。若需要 admin 权限，需由管理员通过 `/api/user/{code}/roles` 接口分配 `admin` 角色。

### 5.3 获取当前登录用户信息

```http
GET /api/auth/info
satoken: <token>
```

**响应 data**：UserVO

```json
{
  "code": "U202412010001",
  "username": "admin001",
  "nickname": "管理员",
  "email": "admin@example.com",
  "phone": "13800138000",
  "avatar": null,
  "gender": null,
  "remark": null,
  "status": 1,
  "roles": ["user"],
  "permissions": ["user:view", "user:update"],
  "createTime": "2024-12-01 10:00:00",
  "updateTime": "2024-12-01 10:00:00"
}
```

> 所有 VO 均不返回数据库自增 ID，对外交互统一使用业务编码（`code`）。

### 5.4 修改当前用户资料

```http
PUT /api/user/profile
Content-Type: application/json
satoken: <token>

{
  "nickname": "新昵称",
  "gender": 1
}
```

> 任何登录用户均可调用，无需管理员权限。

### 5.5 登出

```http
POST /api/auth/logout
satoken: <token>
```

## 六、路径参数规范

所有管理接口的**路径参数均使用业务编码 `code`**，而非数据库自增 ID：

| 操作 | 旧路径（已废弃） | 新路径 |
|------|----------------|--------|
| 查询用户 | `/api/user/{id}` | `/api/user/{code}` |
| 更新用户 | `/api/user/{id}` | `/api/user/{code}` |
| 删除用户 | `/api/user/{id}` | `/api/user/{code}` |
| 分配角色 | `/api/user/{id}/roles` | `/api/user/{code}/roles` |
| 查询角色 | `/api/role/{id}` | `/api/role/{code}` |
| 更新角色 | `/api/role/{id}` | `/api/role/{code}` |
| 删除角色 | `/api/role/{id}` | `/api/role/{code}` |
| 查询权限 | `/api/permission/{id}` | `/api/permission/{code}` |
| 更新权限 | `/api/permission/{id}` | `/api/permission/{code}` |
| 删除权限 | `/api/permission/{id}` | `/api/permission/{code}` |

## 七、UserVO 字段说明

| 字段 | 类型 | 说明 |
|------|------|------|
| code | String | 用户编码（业务唯一标识） |
| username | String | 用户名 |
| nickname | String | 昵称 |
| email | String | 邮箱 |
| phone | String | 手机号 |
| avatar | String | 头像 URL |
| gender | Integer | 性别：0-未知 1-男 2-女 |
| remark | String | 备注 |
| status | Integer | 状态：1-启用 0-禁用 |
| **roles** | `List<String>` | 角色编码列表，如 `["admin", "user"]` |
| **permissions** | `List<String>` | 权限编码列表，如 `["user:create", "user:delete"]` |
| createTime | String | 创建时间 |
| updateTime | String | 更新时间 |

> 注意：所有 VO 均**不包含**数据库自增 `id` 字段。

## 八、DTO 字段说明

### 8.1 RoleDTO（创建/更新角色）

```json
{
  "code": "editor",
  "name": "编辑",
  "status": 1,
  "permissionCodes": ["user:view", "user:update"]
}
```

> `permissionCodes` 为权限编码列表（旧版为 `permissionIds`）。

### 8.2 AssignRoleDTO（给用户分配角色）

```json
{
  "roleCodes": ["admin", "user"]
}
```

> `roleCodes` 为角色编码列表（旧版为 `roleIds`）。

## 九、前端建议实现

### 9.1 Axios 拦截器（请求时自动携带 token）

```typescript
import axios from 'axios'

const api = axios.create({
  baseURL: 'http://localhost:8080',
  timeout: 10000,
})

// 请求拦截器：自动添加 satoken
api.interceptors.request.use((config) => {
  const token = localStorage.getItem('satoken')
  if (token) {
    config.headers['token'] = token
  }
  return config
})

// 响应拦截器：统一处理 401/403
api.interceptors.response.use(
  (response) => response.data,
  (error) => {
    if (error.response?.status === 401) {
      localStorage.removeItem('satoken')
      window.location.href = '/login'
    }
    if (error.response?.status === 403) {
      // 可跳转 403 页面或弹窗提示
      alert('无权限访问')
    }
    return Promise.reject(error)
  }
)

export default api
```

### 9.2 Pinia Auth Store 建议结构

```typescript
import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import api from '@/utils/api'

export interface UserVO {
  code: string
  username: string
  nickname?: string
  email?: string
  phone?: string
  avatar?: string
  gender?: number
  remark?: string
  status?: number
  roles?: string[]
  permissions?: string[]
  createTime?: string
  updateTime?: string
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem('satoken') || '')
  const user = ref<UserVO | null>(null)

  const isLoggedIn = computed(() => !!token.value)
  const roles = computed(() => user.value?.roles || [])
  const permissions = computed(() => user.value?.permissions || [])

  const hasRole = (role: string) => roles.value.includes(role)
  const hasPermission = (perm: string) => permissions.value.includes(perm)

  async function login(username: string, password: string) {
    const res = await api.post('/api/auth/login', { username, password })
    token.value = res.data
    localStorage.setItem('satoken', res.data)
    await fetchUserInfo()
    return res
  }

  async function fetchUserInfo() {
    const res = await api.get('/api/auth/info')
    user.value = res.data
    return res
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem('satoken')
  }

  return {
    token,
    user,
    isLoggedIn,
    roles,
    permissions,
    hasRole,
    hasPermission,
    login,
    fetchUserInfo,
    logout,
  }
})
```

### 9.3 路由守卫建议

```typescript
import { useAuthStore } from '@/stores/auth'
import router from './router'

router.beforeEach(async (to, from, next) => {
  const authStore = useAuthStore()

  // 需要登录的页面
  if (to.meta.requiresAuth && !authStore.isLoggedIn) {
    return next('/login')
  }

  // 需要特定角色的页面
  if (to.meta.requiredRole && !authStore.hasRole(to.meta.requiredRole as string)) {
    return next('/403')
  }

  // 需要特定权限的页面
  if (to.meta.requiredPermission && !authStore.hasPermission(to.meta.requiredPermission as string)) {
    return next('/403')
  }

  next()
})
```

路由配置示例：

```typescript
{
  path: '/admin/users',
  component: () => import('@/views/UserManage.vue'),
  meta: {
    requiresAuth: true,
    requiredPermission: 'user:manage'
  }
}
```

### 9.4 按钮级权限控制（指令示例）

```vue
<template>
  <!-- 仅当用户拥有 user:create 权限时显示 -->
  <button v-permission="'user:create'">新增用户</button>

  <!-- 仅当用户拥有 admin 角色时显示 -->
  <button v-role="'admin'">系统设置</button>
</template>
```

```typescript
// directives/permission.ts
import { useAuthStore } from '@/stores/auth'

export const permission = {
  mounted(el: HTMLElement, binding: any) {
    const authStore = useAuthStore()
    if (!authStore.hasPermission(binding.value)) {
      el.parentNode?.removeChild(el)
    }
  },
}
```

## 十、权限码对照表

| 权限码 | 说明 | 默认拥有者 |
|--------|------|------------|
| user:view | 查看用户 | admin, user |
| user:create | 创建用户 | admin |
| user:update | 更新用户 | admin, user |
| user:delete | 删除用户 | admin |
| role:view | 查看角色 | admin |
| role:create | 创建角色 | admin |
| role:update | 更新角色 | admin |
| role:delete | 删除角色 | admin |
| permission:view | 查看权限 | admin |
| permission:create | 创建权限 | admin |
| permission:update | 更新权限 | admin |
| permission:delete | 删除权限 | admin |
