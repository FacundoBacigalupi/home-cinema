import client from './client'

export const requestsApi = {
  createRequest: (externalId: string, type: string, title: string, note?: string) =>
    client.post('/requests', { externalId, type, title, note }),

  getMyRequests: () =>
    client.get('/requests/mine'),

  getAll: () =>
    client.get('/requests', { validateStatus: (s) => s < 500 }),

  remove: (titleId: number) => client.delete(`/requests/title/${titleId}`),

  getAdminRequests: () =>
    client.get('/admin/requests'),

  updateRequest: (id: number, status: string) =>
    client.patch(`/admin/requests/${id}`, { status }),
}
