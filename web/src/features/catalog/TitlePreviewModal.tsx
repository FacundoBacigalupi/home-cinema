import React, { useState, useEffect, useRef } from 'react'
import { useNavigate } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { requestsApi } from '../../api/requestsApi'
import type { TitleCard } from '../../api/catalogApi'
import WhereToWatch from '../../components/WhereToWatch'
import { offline } from '../../offline/bridge'

const TMDB_BACKDROP = '/posters/tmdb/w780'
const TMDB_POSTER   = '/posters/tmdb/w342'

interface Props {
  title: TitleCard
  onClose: () => void
  onRequestSuccess?: () => void
}

export default function TitlePreviewModal({ title, onClose, onRequestSuccess }: Props) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const [requesting, setRequesting] = useState(false)
  const [requested, setRequested] = useState(title.status === 'REQUESTED')
  const [error, setError] = useState('')

  // The remote starts on what the dialog is for, so OK twice requests a title.
  const primary = useRef<HTMLButtonElement>(null)
  const close = useRef<HTMLButtonElement>(null)
  useEffect(() => {
    const opener = document.activeElement as HTMLElement | null
    // With nothing to do, OK closes it again.
    ;(primary.current || close.current)?.focus()
    return () => { if (opener && document.contains(opener)) opener.focus() }
  }, [])

  // Close on Escape
  useEffect(() => {
    const handler = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose() }
    document.addEventListener('keydown', handler)
    return () => document.removeEventListener('keydown', handler)
  }, [onClose])

  const backdropSrc = title.backdropPath
    ? (title.backdropPath.startsWith('http') ? title.backdropPath : TMDB_BACKDROP + title.backdropPath)
    : title.posterPath
      ? (title.posterPath.startsWith('http') ? title.posterPath : TMDB_POSTER + title.posterPath)
      : null

  const year = title.releaseDate ? title.releaseDate.substring(0, 4) : null

  const handlePlay = () => {
    if (title.id) navigate(`/title/${title.id}`)
    onClose()
  }

  const handleRequest = async () => {
    if (requesting || requested) return
    setRequesting(true)
    setError('')
    try {
      await requestsApi.createRequest(title.externalId, title.type, title.title, '')
      setRequested(true)
      onRequestSuccess?.()
      onClose()
    } catch (e: any) {
      const msg = e.response?.data?.message
      if (msg?.includes('already')) {
        setRequested(true)
        onClose()
      } else {
        setError(msg || t('error.generic'))
      }
    } finally {
      setRequesting(false)
    }
  }

  const handleMoreInfo = () => {
    if (title.id) navigate(`/title/${title.id}`)
    onClose()
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/75"
      onClick={onClose}
    >
      <div
        role="dialog"
        className="relative w-full max-w-lg mx-4 rounded-xl shadow-2xl bg-cinema-surface overflow-hidden max-h-[90vh] flex flex-col"
        onClick={e => e.stopPropagation()}
      >
        {/* Backdrop */}
        <div className="relative h-56 flex-shrink bg-cinema-card" style={{ height: 'min(14rem, 28vh)' }}>
          {backdropSrc && (
            <img
              src={backdropSrc}
              alt={title.title}
              className="w-full h-full object-cover"
            />
          )}
          <div className="absolute inset-0 bg-gradient-to-t from-cinema-surface via-cinema-surface/20 to-transparent" />

          {/* Close button */}
          <button
            ref={close}
            aria-label={t('action.close')}
            onClick={onClose}
            className="absolute top-3 right-3 bg-black/60 hover:bg-black text-white rounded-full w-8 h-8 flex items-center justify-center text-lg leading-none transition"
          >
            ×
          </button>

          {/* Type badge */}
          <div className="absolute top-3 left-3 bg-black/60 text-cinema-muted text-xs font-semibold px-2 py-0.5 rounded uppercase tracking-wide">
            {title.type === 'SERIES' ? t('common.series') : t('common.movie')}
          </div>
        </div>

        {/* Info */}
        <div data-scroll className="px-5 pt-3 pb-2 overflow-y-auto min-h-0 flex-1">
          <h2 className="text-xl font-bold text-white leading-snug mb-1">{title.title}</h2>

          <div className="flex items-center gap-3 text-sm mb-3">
            {year && <span className="text-cinema-muted">{year}</span>}
            {title.voteAverage && title.voteAverage > 0 && (
              <span className="text-cinema-gold font-semibold">★ {title.voteAverage.toFixed(1)}</span>
            )}
          </div>

          {title.overview && (
            <p className="text-cinema-muted text-sm leading-relaxed mb-4">
              {title.overview}
            </p>
          )}

          <WhereToWatch type={title.type} externalId={title.externalId} onServer={title.status === 'AVAILABLE'} />

        </div>

        {/* Actions: outside the scrolling text, so a long description never hides them */}
        <div className="px-5 pt-2 pb-5 flex-shrink-0">
          {error && (
            <p className="text-red-400 text-xs mb-3">{error}</p>
          )}
          <div className="flex gap-3">
            {title.status === 'AVAILABLE' && offline && (
              <p className="text-cinema-muted text-sm py-2">{t('offline.play')}</p>
            )}

            {title.status === 'AVAILABLE' && !offline && (
              <button
                ref={primary}
                onClick={handlePlay}
                className="flex items-center gap-2 bg-white text-black font-bold px-5 py-2.5 rounded-lg hover:bg-gray-200 transition text-sm"
              >
                <svg className="w-4 h-4" fill="currentColor" viewBox="0 0 24 24">
                  <path d="M8 5v14l11-7z" />
                </svg>
                {t('action.play')}
              </button>
            )}

            {(title.status === 'NOT_AVAILABLE') && (
              <button
                ref={primary}
                onClick={handleRequest}
                aria-disabled={requesting || requested}
                className="flex items-center gap-2 bg-cinema-accent hover:bg-cinema-accent-hover aria-disabled:opacity-60 text-white font-bold px-5 py-2.5 rounded-lg transition text-sm"
              >
                {requested ? '✓ ' + t('status.requested') : requesting ? t('common.loading') : '+ ' + t('action.request')}
              </button>
            )}

            {title.status === 'REQUESTED' && (
              <div className="flex items-center gap-2 bg-yellow-700/40 text-yellow-300 text-sm font-semibold px-4 py-2.5 rounded-lg">
                ⏳ {t('status.requested')}
              </div>
            )}

            {title.id && !requested && title.status !== 'REQUESTED' && (
              <button
                onClick={handleMoreInfo}
                className="flex items-center gap-2 border border-cinema-border text-cinema-muted hover:text-white hover:border-white px-4 py-2.5 rounded-lg transition text-sm"
              >
                {t('action.moreInfo')}
              </button>
            )}
          </div>
        </div>
      </div>
    </div>
  )
}
