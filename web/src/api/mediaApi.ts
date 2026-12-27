import client from './client'

export interface MediaFileItem {
  id: number
  name: string
  folder: string
  size: number
  durationSec: number
  status: 'PROCESSING' | 'AVAILABLE' | 'FAILED' | 'UNMATCHED'
  titleName?: string
  season?: number
  episode?: number
}

export interface ImportableFile {
  path: string
  size: number
  added: boolean
}

export type MediaKind = 'movie' | 'series'

export const mediaApi = {
  files: () => client.get<MediaFileItem[]>('/admin/files'),

  remove: (id: number) => client.delete(`/admin/files/${id}`),

  identify: (id: number, body: { externalId: string; type: string; season?: number; episode?: number }) =>
    client.post(`/admin/files/${id}/identify`, body),

  importable: () => client.get<{ folder: string; files: ImportableFile[] }>('/admin/import'),

  importFiles: (paths: string[], kind: MediaKind, show: string) =>
    client.post('/admin/import', { paths, kind, show }),

  upload: (file: File, kind: MediaKind, show: string, onProgress: (percent: number) => void) =>
    client.post('/admin/upload', file, {
      params: { kind, show, name: file.name },
      headers: { 'Content-Type': 'application/octet-stream' },
      onUploadProgress: event => onProgress(Math.round((event.loaded * 100) / (event.total || file.size))),
    }),
}

export function formatSize(bytes: number): string {
  return bytes >= 1e9 ? `${(bytes / 1e9).toFixed(1)} GB` : `${Math.max(1, Math.round(bytes / 1e6))} MB`
}
