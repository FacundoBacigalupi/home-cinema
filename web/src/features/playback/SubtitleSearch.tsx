import React, { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { playbackApi, type OnlineSubtitle } from '../../api/playbackApi'

interface Props {
  mediaFileId: number
  onDownloaded: (trackId: number) => void
  onClose: () => void
}

export default function SubtitleSearch({ mediaFileId, onDownloaded, onClose }: Props) {
  const { t, i18n } = useTranslation()
  const [results, setResults] = useState<OnlineSubtitle[] | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const panelRef = useRef<HTMLDivElement>(null)

  const describe = (err: any) =>
    t(`player.subtitleErrors.${err?.response?.data?.code}`, { defaultValue: t('player.subtitleErrors.UNAVAILABLE') })

  useEffect(() => {
    let cancelled = false
    const languages = i18n.language.startsWith('es') ? 'es,en' : 'en,es'
    playbackApi.searchSubtitles(mediaFileId, languages)
      .then(res => { if (!cancelled) setResults(res.data) })
      .catch(err => { if (!cancelled) { setError(describe(err)); setResults([]) } })
    return () => { cancelled = true }
  }, [mediaFileId])

  // Keep a focused control so a remote can move through the list.
  useEffect(() => {
    panelRef.current?.querySelector<HTMLElement>('button')?.focus()
  }, [results])

  const download = async (subtitle: OnlineSubtitle) => {
    setBusy(true)
    setError('')
    try {
      const res = await playbackApi.downloadSubtitle(mediaFileId, subtitle)
      onDownloaded(res.data.trackId)
    } catch (err) {
      setError(describe(err))
    } finally {
      setBusy(false)
    }
  }

  // The player also listens for the arrows, so they stop here.
  const handleKeyDown = (e: React.KeyboardEvent) => {
    e.stopPropagation()
    if (e.key === 'Escape' || e.key === 'Backspace') { onClose(); return }
    if (e.key !== 'ArrowUp' && e.key !== 'ArrowDown') return
    e.preventDefault()
    const items = Array.from(panelRef.current?.querySelectorAll<HTMLElement>('button') ?? [])
    const index = items.indexOf(document.activeElement as HTMLElement)
    items[index + (e.key === 'ArrowDown' ? 1 : -1)]?.focus()
  }

  const itemClass = 'block w-full text-left text-sm px-3 py-2 rounded text-white hover:bg-cinema-hover focus:outline-none focus:ring-2 focus:ring-cinema-accent disabled:opacity-50'

  return (
    <div className="absolute inset-0 z-40 flex items-center justify-center bg-black/70 px-4" onKeyDown={handleKeyDown}>
      <div ref={panelRef} role="dialog" aria-label={t('player.searchSubtitles')}
        className="bg-cinema-surface rounded-xl p-4 w-full max-w-xl max-h-[70vh] flex flex-col gap-2">
        <div className="flex items-center justify-between gap-3">
          <h2 className="text-white font-semibold">{t('player.searchSubtitles')}</h2>
          <button onClick={onClose} className="text-cinema-muted text-sm px-3 py-1 rounded focus:outline-none focus:ring-2 focus:ring-cinema-accent">
            {t('action.back')}
          </button>
        </div>
        {error && <p className="text-red-400 text-sm" role="alert">{error}</p>}
        {results === null && <p className="text-cinema-muted text-sm">{t('common.loading')}</p>}
        {results?.length === 0 && !error && <p className="text-cinema-muted text-sm">{t('player.noSubtitlesFound')}</p>}
        <div className="overflow-y-auto">
          {results?.map(s => (
            <button key={s.fileId} disabled={busy} onClick={() => download(s)} className={itemClass}>
              <span className="font-semibold uppercase mr-2">{s.language}</span>
              {s.release}
              {s.hearingImpaired && <span className="ml-2 text-cinema-muted">SDH</span>}
              {s.matchesFile && <span className="ml-2 text-green-400">{t('player.matchesFile')}</span>}
            </button>
          ))}
        </div>
      </div>
    </div>
  )
}
