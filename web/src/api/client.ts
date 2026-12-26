import axios from 'axios'
import { getProfileId } from './profile'

const client = axios.create({
  baseURL: '/api/v1',
  headers: { 'Content-Type': 'application/json' },
})

client.interceptors.request.use(config => {
  const profileId = getProfileId()
  if (profileId) config.headers['X-Profile-Id'] = profileId
  return config
})

export default client
