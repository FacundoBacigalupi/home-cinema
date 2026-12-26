import client from './client'

export interface Profile {
  id: number
  name: string
  isMain: boolean
}

export const profilesApi = {
  list: () => client.get<Profile[]>('/profiles'),
  create: (name: string) => client.post<Profile>('/profiles', { name }),
  remove: (id: number) => client.delete(`/profiles/${id}`),
}
