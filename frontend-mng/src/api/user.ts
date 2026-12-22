import http, { unwrap } from './http'
import type { AssignRoleDTO, PageResult, RegisterDTO, RoleVO, UserDTO, UserVO } from './types'

export function listUsers(
  page: number,
  size: number,
  signal?: AbortSignal,
): Promise<PageResult<UserVO>> {
  return unwrap<PageResult<UserVO>>(http.get('/user/list', { params: { page, size }, signal }))
}

export function createUser(dto: RegisterDTO): Promise<UserVO> {
  return unwrap<UserVO>(http.post('/user', dto))
}

export function getUser(code: string): Promise<UserVO> {
  return unwrap<UserVO>(http.get(`/user/${code}`))
}

export function updateUser(code: string, dto: UserDTO): Promise<UserVO> {
  return unwrap<UserVO>(http.put(`/user/${code}`, dto))
}

export function updateProfile(dto: UserDTO): Promise<UserVO> {
  return unwrap<UserVO>(http.put('/user/profile', dto))
}

export function assignRoles(code: string, dto: AssignRoleDTO): Promise<void> {
  return unwrap<void>(http.post(`/user/${code}/roles`, dto))
}

export function getUserRoles(code: string): Promise<RoleVO[]> {
  return unwrap<RoleVO[]>(http.get(`/user/${code}/roles`))
}

export function deleteUser(code: string): Promise<void> {
  return unwrap<void>(http.delete(`/user/${code}`))
}
