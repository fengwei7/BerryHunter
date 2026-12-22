import { getToken } from './http'

export function exportData(sourceName: 'user' | 'role'): void {
  const token = getToken() || ''
  window.open(`/api/export/${sourceName}?Token=${encodeURIComponent(token)}`, '_blank')
}
