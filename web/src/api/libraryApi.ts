import client from './client'

export const libraryApi = {
  getTitles: (page = 0, size = 50) =>
    client.get('/library/titles', { params: { page, size } }),

  getRecentlyAdded: (limit = 20) =>
    client.get('/library/recently-added', { params: { limit } }),

  /** Deletes its files from the server's disk. */
  removeTitle: (titleId: number) => client.delete(`/admin/titles/${titleId}`),

  getUnmatched: () =>
    client.get('/library/unmatched'),

  triggerScan: () =>
    client.post('/admin/scan'),

  getScanStatus: () =>
    client.get('/admin/scan/status'),
}
