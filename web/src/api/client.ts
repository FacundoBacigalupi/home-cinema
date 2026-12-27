import axios from 'axios'
import { getProfileId } from './profile'
import { bridge } from '../offline/bridge'
import { offlineCatalog } from '../offline/catalog'

const client = axios.create({
  baseURL: '/api/v1',
  headers: { 'Content-Type': 'application/json' },
})

client.interceptors.request.use(config => {
  const profileId = getProfileId()
  if (profileId) config.headers['X-Profile-Id'] = profileId
  return config
})

// Without the server, the TV app answers the same calls itself.
if (bridge) client.defaults.adapter = offlineCatalog(bridge)

export default client
