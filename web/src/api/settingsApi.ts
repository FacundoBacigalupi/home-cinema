import client from './client'

export const settingsApi = {
  getSettings: () =>
    client.get<Record<string, string>>('/settings'),

  updateSettings: (updates: Record<string, string>) =>
    client.patch('/settings', updates),

  getLanguages: () =>
    client.get('/settings/languages'),

  updateUserPreferences: (prefs: { preferredUiLanguage?: string; preferredContentLanguage?: string }) =>
    client.patch('/settings/user-preferences', prefs),

  getServerInfo: () =>
    client.get('/server/info'),
}
