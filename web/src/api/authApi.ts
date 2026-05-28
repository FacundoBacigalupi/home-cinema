import client from './client'

export const authApi = {
  serverInfo: () => client.get('/server/info'),
}
