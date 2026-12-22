import http, { unwrap } from './http'
import type { FileVO } from './types'

export function uploadFile(file: File): Promise<FileVO> {
  const formData = new FormData()
  formData.append('file', file)
  return unwrap<FileVO>(
    http.post('/file', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    }),
  )
}
