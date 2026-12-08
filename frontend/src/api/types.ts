/** 后端统一响应结构 */
export interface Result<T> {
  code: number
  message: string
  data: T
  timestamp: number
}

/** Spring Data Page 序列化结构 */
export interface PageResult<T> {
  content: T[]
  totalElements: number
  totalPages: number
  number: number
  size: number
}

export interface UserVO {
  code: string
  username: string
  nickname: string | null
  email: string | null
  phone: string | null
  avatar: string | null
  gender: number | null
  remark: string | null
  status: number
  roles: string[]
  permissions: string[]
  createTime: string | null
  updateTime: string | null
}

export interface RoleVO {
  code: string
  name: string
  sort: number | null
  status: number
  remark: string | null
  permissions: string[]
  createTime: string | null
  updateTime: string | null
}

export interface PermissionVO {
  code: string
  name: string
  type: string
  parentId: number | null
  sort: number | null
  status: number
  remark: string | null
  createTime: string | null
  updateTime: string | null
}

export interface LoginDTO {
  username: string
  password: string
}

export interface RegisterDTO {
  username: string
  password: string
  nickname?: string
  email?: string
  phone?: string
}

export interface UserDTO {
  nickname?: string | null
  email?: string | null
  phone?: string | null
  avatar?: string | null
  gender?: number | null
  remark?: string | null
  status?: number | null
}

export interface RoleDTO {
  code: string
  name: string
  sort?: number | null
  status?: number | null
  remark?: string | null
  permissionCodes?: string[]
}

export interface PermissionDTO {
  code: string
  name: string
  type: string
  parentId?: number | null
  sort?: number | null
  status?: number | null
  remark?: string | null
}

export interface ChangePasswordDTO {
  oldPassword: string
  newPassword: string
}

export interface AssignRoleDTO {
  roleCodes: string[]
}