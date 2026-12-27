import React, { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { bridge } from './bridge'

/** True once the app finds the server again while it is showing the offline catalog. */
function useServerBack() {
  const [back, setBack] = useState(false)
  useEffect(() => {
    window.serverIsBack = () => setBack(true)
    return () => { delete window.serverIsBack }
  }, [])
  return back
}

/** The sign in the top bar; it turns into the way back once the server answers. */
export function OfflineBadge() {
  const { t } = useTranslation()
  const back = useServerBack()

  if (back) {
    return (
      <button type="button" onClick={() => bridge?.retry()} data-focusable="true"
        className="rounded-full border border-green-500 bg-cinema-surface text-green-400 text-xs font-semibold px-3 py-1 hover:border-white">
        {t('offline.back')}
      </button>
    )
  }
  return (
    <span role="status" className="flex items-center gap-1.5 rounded-full bg-cinema-surface border border-cinema-border text-cinema-muted text-xs font-medium px-3 py-1">
      <span aria-hidden="true" className="h-1.5 w-1.5 rounded-full bg-yellow-400" />
      {t('offline.badge')}
    </span>
  )
}

/** Shown instead of the sections that only the server can fill. */
export function NeedsServer() {
  const { t } = useTranslation()
  const button = 'rounded-lg border border-cinema-border bg-cinema-surface text-white text-sm font-medium px-5 py-2.5 hover:border-white'
  return (
    <div className="min-h-screen bg-cinema-bg px-6 py-24 text-center">
      <h1 className="text-2xl font-bold text-white mb-2">{t('offline.badge')}</h1>
      <p className="text-cinema-muted mb-6">{t('offline.needsServer')}</p>
      <div className="flex flex-wrap justify-center gap-3">
        <button type="button" onClick={() => bridge?.retry()} data-focusable="true" className={button}>
          {t('offline.retry')}
        </button>
        <button type="button" onClick={() => bridge?.settings()} data-focusable="true" className={button}>
          {t('offline.address')}
        </button>
      </div>
    </div>
  )
}
