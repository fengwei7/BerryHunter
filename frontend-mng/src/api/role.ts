import http, { unwrap } from './http'
import type { RoleDTO, RoleVO } from './types'

export function listRoles(): Promise<RoleVO[]> {
  return unwrap<RoleVO[]>(http.get('/role/list'))
}

export function getRole(code: string): Promise<RoleVO> {
  return unwrap<RoleVO>(http.get(`/role/${code}`))
}

export function createRole(dto: RoleDTO): Promise<RoleVO> {
  return unwrap<RoleVO>(http.post('/role', dto))
}

export function updateRole(code: string, dto: RoleDTO): Promise<RoleVO> {
  return unwrap<RoleVO>(http.put(`/role/${code}`, dto))
}

export function deleteRole(code: string): Promise<void> {
  return unwrap<void>(http.delete(`/role/${code}`))
}