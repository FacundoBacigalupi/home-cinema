import client from './client'

export const adminApi = {
  getStats: () => client.get('/admin/stats'),
  getJobs: (limit = 20) => client.get('/admin/jobs', { params: { limit } }),
  getErrors: () => client.get('/admin/errors'),
  resolveError: (id: number) => client.post(`/admin/errors/${id}/resolve`),
  triggerScan: () => client.post('/admin/scan'),
  getScanStatus: () => client.get('/admin/scan/status'),
  triggerMatch: () => client.post('/admin/match'),
  clearHlsCache: () => client.post('/admin/cache/hls/clear'),
}
