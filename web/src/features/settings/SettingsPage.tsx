import React, { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { settingsApi } from '../../api/settingsApi'
import { authApi } from '../../api/authApi'
import { changeLanguage } from '../../i18n'
import ServersSection from './ServersSection'
import NotificationsSection from './NotificationsSection'

export default function SettingsPage() {
  const { t, i18n } = useTranslation()
  const [settings, setSettings] = useState<Record<string, string>>({})
  const [serverInfo, setServerInfo] = useState<any>(null)
  const [uiLang, setUiLang] = useState(i18n.language)
  const [saved, setSaved] = useState(false)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    Promise.allSettled([
      settingsApi.getSettings(),
      authApi.serverInfo(),
    ]).then(([settingsRes, infoRes]) => {
      if (settingsRes.status === 'fulfilled') setSettings(settingsRes.value.data)
      if (infoRes.status === 'fulfilled') setServerInfo(infoRes.value.data)
    }).finally(() => setLoading(false))
  }, [])

  const handleSaveUiLang = () => {
    changeLanguage(uiLang)
    setSaved(true)
    setTimeout(() => setSaved(false), 2000)
  }

  const handleSave = async (updates: Record<string, string>) => {
    await settingsApi.updateSettings(updates)
    setSettings(current => ({ ...current, ...updates }))
    setSaved(true)
    setTimeout(() => setSaved(false), 2000)
  }

  if (loading) {
    return (
      <div className="min-h-screen bg-cinema-bg px-6 md:px-10 pt-8">
        <div className="max-w-2xl mx-auto space-y-4">
          {Array.from({ length: 4 }).map((_, i) => <div key={i} className="h-20 skeleton rounded-xl" />)}
        </div>
      </div>
    )
  }

  return (
    <div className="min-h-screen bg-cinema-bg px-6 md:px-10 pt-8 pb-20">
      <div className="max-w-2xl mx-auto">
        <h1 className="text-2xl font-bold text-white mb-8">{t('settings.title')}</h1>

        {saved && (
          <div className="bg-green-900/40 border border-green-700 text-green-300 px-4 py-3 rounded-xl mb-6">
            {t('settings.saved')}
          </div>
        )}

        {/* Interface Language */}
        <section className="bg-cinema-surface rounded-2xl p-6 mb-4">
          <h2 className="font-semibold text-white mb-4">{t('settings.language')}</h2>
          <div className="flex gap-3">
            {[
              { code: 'en', label: 'English' },
              { code: 'es', label: 'Español' },
            ].map(l => (
              <button
                key={l.code}
                onClick={() => setUiLang(l.code)}
                className={`px-4 py-2 rounded-lg border-2 text-sm font-medium transition ${uiLang === l.code ? 'border-cinema-accent bg-cinema-accent/10 text-white' : 'border-cinema-border text-cinema-muted hover:border-white'}`}
              >
                {l.label}
              </button>
            ))}
          </div>
          <button
            onClick={handleSaveUiLang}
            className="mt-4 bg-cinema-accent hover:bg-cinema-accent-hover text-white font-semibold px-4 py-2 rounded-lg text-sm transition"
          >
            {t('action.save')}
          </button>
        </section>

        <ServersSection />

        {/* TMDb API Key */}
        <section className="bg-cinema-surface rounded-2xl p-6 mb-4">
          <h2 className="font-semibold text-white mb-2">{t('settings.tmdbApiKey')}</h2>
          <p className="text-cinema-muted text-sm mb-4">{t('onboarding.tmdbKeyInfo')}</p>
          <SettingsForm
            fields={[{ key: 'metadata.tmdbApiKey', label: t('settings.tmdbApiKey') }]}
            values={settings}
            onSave={handleSave}
          />
        </section>

        {/* Streaming services */}
        <section className="bg-cinema-surface rounded-2xl p-6 mb-4">
          <h2 className="font-semibold text-white mb-4">{t('settings.region')}</h2>
          <SettingsForm
            fields={[{ key: 'metadata.region', label: t('settings.region') }]}
            values={{ 'metadata.region': 'UY', ...settings }}
            onSave={handleSave}
          />
        </section>

        <NotificationsSection topic={settings['notifications.ntfyTopic'] || ''}
          onSave={topic => handleSave({ 'notifications.ntfyTopic': topic })} />

        {/* Online subtitles */}
        <section className="bg-cinema-surface rounded-2xl p-6 mb-4">
          <h2 className="font-semibold text-white mb-2">{t('settings.subtitles')}</h2>
          <p className="text-cinema-muted text-sm mb-4">{t('settings.subtitlesInfo')}</p>
          <SettingsForm
            fields={[
              { key: 'subtitles.opensubtitlesApiKey', label: t('settings.apiKey') },
              { key: 'subtitles.opensubtitlesUsername', label: t('settings.username') },
              { key: 'subtitles.opensubtitlesPassword', label: t('settings.password'), secret: true },
            ]}
            values={settings}
            onSave={handleSave}
          />
        </section>

        {/* Server info */}
        {serverInfo && (
          <section className="bg-cinema-surface rounded-2xl p-6">
            <h2 className="font-semibold text-white mb-4">{t('settings.serverInfo')}</h2>
            <dl className="space-y-2">
              <InfoRow label={t('settings.port')} value={String(serverInfo.port)} />
              <InfoRow label="Version" value={serverInfo.version} />
              {serverInfo.lanUrls?.map((url: string) => (
                <InfoRow key={url} label="URL" value={url} />
              ))}
            </dl>
          </section>
        )}
      </div>
    </div>
  )
}

function InfoRow({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex justify-between items-center py-1">
      <dt className="text-cinema-muted text-sm">{label}</dt>
      <dd className="text-white text-sm font-mono">{value}</dd>
    </div>
  )
}

interface Field {
  key: string
  label: string
  /** Never sent back by the server: left blank means unchanged. */
  secret?: boolean
}

function SettingsForm({ fields, values, onSave }: {
  fields: Field[]
  values: Record<string, string>
  onSave: (updates: Record<string, string>) => Promise<void>
}) {
  const { t } = useTranslation()
  const [edited, setEdited] = useState<Record<string, string>>({})
  const [loading, setLoading] = useState(false)

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setLoading(true)
    try {
      await onSave(edited)
      setEdited({})
    } finally {
      setLoading(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex flex-col gap-3 items-start">
      {fields.map(field => (
        <input
          key={field.key}
          type={field.secret ? 'password' : 'text'}
          aria-label={field.label}
          placeholder={field.label}
          autoComplete={field.secret ? 'new-password' : 'off'}
          value={edited[field.key] ?? values[field.key] ?? ''}
          onChange={e => setEdited(current => ({ ...current, [field.key]: e.target.value }))}
          className="w-full bg-cinema-card border border-cinema-border text-white rounded-lg px-4 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-cinema-accent"
        />
      ))}
      <button type="submit" disabled={loading || Object.keys(edited).length === 0}
        className="bg-cinema-accent hover:bg-cinema-accent-hover disabled:opacity-50 text-white font-semibold px-4 py-2 rounded-lg text-sm transition">
        {loading ? t('common.loading') : t('action.save')}
      </button>
    </form>
  )
}
