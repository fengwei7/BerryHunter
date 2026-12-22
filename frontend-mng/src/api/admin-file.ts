import http, { unwrap } from './http'
import type { AdminFileVO, PageResult } from './types'

export function listAdminFiles(
  page: number,
  size: number,
  params?: {
    uploaderCode?: string
    startDate?: string
    endDate?: string
    fileName?: string
  },
): Promise<PageResult<AdminFileVO>> {
  return unwrap<PageResult<AdminFileVO>>(
    http.get('/admin/file/list', { params: { page, size, ...params } }),
  )
}

export function deleteAdminFile(code: string): Promise<void> {
  return unwrap<void>(http.delete(`/admin/file/${code}`))
}
