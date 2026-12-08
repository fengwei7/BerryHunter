import http, { unwrap } from './http'
import type { PermissionDTO, PermissionVO } from './types'

export function listPermissions(): Promise<PermissionVO[]> {
  return unwrap<PermissionVO[]>(http.get('/permission/list'))
}

export function getPermission(code: string): Promise<PermissionVO> {
  return unwrap<PermissionVO>(http.get(`/permission/${code}`))
}

export function createPermission(dto: PermissionDTO): Promise<PermissionVO> {
  return unwrap<PermissionVO>(http.post('/permission', dto))
}

export function updatePermission(code: string, dto: PermissionDTO): Promise<PermissionVO> {
  return unwrap<PermissionVO>(http.put(`/permission/${code}`, dto))
}

export function deletePermission(code: string): Promise<void> {
  return unwrap<void>(http.delete(`/permission/${code}`))
}