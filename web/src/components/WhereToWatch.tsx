import React, { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { catalogApi, type StreamingService, type WatchProviders } from '../api/catalogApi'

const TMDB_LOGO = '/posters/tmdb/w92'

interface Props {
  type: string
  externalId?: string
  /** True when the title is in the library, so it can be played here. */
  onServer: boolean
}

export default function WhereToWatch({ type, externalId, onServer }: Props) {
  const { t, i18n } = useTranslation()
  const [providers, setProviders] = useState<WatchProviders | null>(null)

  useEffect(() => {
    setProviders(null)
    if (!externalId) return
    let cancelled = false
    catalogApi.getProviders(type, externalId)
      .then(res => { if (!cancelled) setProviders(res.data) })
      .catch(() => {})
    return () => { cancelled = true }
  }, [type, externalId])

  if (!providers) return null

  const groups: [string, StreamingService[]][] = [
    ['stream', providers.stream], ['rent', providers.rent], ['buy', providers.buy],
  ]
  const offered = groups.filter(([, services]) => services.length > 0)

  let country = providers.region
  try {
    country = new Intl.DisplayNames([i18n.language], { type: 'region' }).of(providers.region) ?? country
  } catch {
    // An unknown code is shown as it is.
  }

  return (
    <div className="mb-4">
      <h3 className="text-sm font-semibold text-cinema-muted uppercase mb-2">
        {t('providers.title', { country })}
      </h3>
      {onServer && <p className="text-green-400 text-sm mb-2">▶ {t('providers.onServer')}</p>}
      {offered.length === 0 && <p className="text-cinema-muted text-sm">{t('providers.none')}</p>}
      {offered.map(([kind, services]) => (
        <div key={kind} className="flex items-center gap-3 mb-2">
          <span className="text-cinema-muted text-xs w-24 shrink-0">{t(`providers.${kind}`)}</span>
          <ul className="flex flex-wrap gap-2">
            {services.map(s => (
              <li key={s.name} title={s.name}>
                {s.logoPath
                  ? <img src={TMDB_LOGO + s.logoPath} alt={s.name} className="w-9 h-9 rounded-lg" />
                  : <span className="text-white text-xs bg-cinema-card rounded px-2 py-1">{s.name}</span>}
              </li>
            ))}
          </ul>
        </div>
      ))}
      {providers.link && offered.length > 0 && (
        <a href={providers.link} target="_blank" rel="noreferrer"
          className="inline-block text-xs text-cinema-muted hover:text-white underline rounded focus:outline-none focus:ring-2 focus:ring-cinema-accent">
          {t('providers.open')}
        </a>
      )}
      {offered.length > 0 && <p className="text-[10px] text-cinema-muted mt-1">{t('providers.source')}</p>}
    </div>
  )
}
