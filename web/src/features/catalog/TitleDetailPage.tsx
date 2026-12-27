import React, { useEffect, useRef, useState } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { catalogApi } from '../../api/catalogApi'
import { requestsApi } from '../../api/requestsApi'
import WhereToWatch from '../../components/WhereToWatch'
import { offline } from '../../offline/bridge'
import type { TitleCard } from '../../api/catalogApi'

const TMDB_BACKDROP = '/posters/tmdb/w1280'
const TMDB_POSTER = '/posters/tmdb/w500'

export default function TitleDetailPage() {
  const { id } = useParams<{ id: string }>()
  const { t } = useTranslation()
  const navigate = useNavigate()
  const [title, setTitle] = useState<any>(null)
  const [loading, setLoading] = useState(true)
  const [requesting, setRequesting] = useState(false)
  const [error, setError] = useState('')
  const request = useRef<HTMLButtonElement>(null)

  // As in the preview dialog: the remote starts on the button.
  useEffect(() => { request.current?.focus() }, [title])

  const leave = () => {
    if (window.history.state?.idx > 0) navigate(-1)
    else navigate('/')
  }

  const handleRequest = async () => {
    if (requesting) return
    setRequesting(true)
    setError('')
    try {
      await requestsApi.createRequest(title.externalId, title.type, title.title, '')
      leave()
    } catch (e: any) {
      const message = e.response?.data?.message
      if (message?.includes('already')) leave()
      else setError(message || t('error.generic'))
      setRequesting(false)
    }
  }

  useEffect(() => {
    if (!id) return
    catalogApi.getTitle(parseInt(id))
      .then(res => {
        setTitle(res.data)
      })
      .catch(() => {})
      .finally(() => setLoading(false))
  }, [id])

  const handlePlay = async () => {
    if (!title?.mediaFiles?.length) return
    const mf = title.mediaFiles[0]
    navigate(`/watch/${mf.id}`, { state: { titleId: title.id } })
  }

  if (loading) {
    return (
      <div className="min-h-screen bg-cinema-bg">
        <div className="w-full h-96 skeleton" />
        <div className="px-6 md:px-10 py-8">
          <div className="h-8 w-64 skeleton rounded mb-4" />
          <div className="h-4 w-full skeleton rounded mb-2" />
          <div className="h-4 w-3/4 skeleton rounded" />
        </div>
      </div>
    )
  }

  if (!title) {
    return (
      <div className="min-h-screen bg-cinema-bg flex items-center justify-center">
        <p className="text-cinema-muted">{t('error.notFound')}</p>
      </div>
    )
  }

  const backdropSrc = title.backdropPath
    ? (title.backdropPath.startsWith('http') ? title.backdropPath : TMDB_BACKDROP + title.backdropPath)
    : null
  const posterSrc = title.posterPath
    ? (title.posterPath.startsWith('http') ? title.posterPath : TMDB_POSTER + title.posterPath)
    : null

  const isAvailable = title.status === 'AVAILABLE'

  return (
    <div className="min-h-screen bg-cinema-bg">
      {/* Backdrop */}
      <div className="relative w-full h-[50vh] min-h-[350px] overflow-hidden">
        {backdropSrc ? (
          <img src={backdropSrc} alt={title.title} className="absolute inset-0 w-full h-full object-cover" />
        ) : (
          <div className="absolute inset-0 bg-cinema-card" />
        )}
        <div className="absolute inset-0 bg-gradient-hero" />
        <div className="absolute inset-0 bg-gradient-bottom" />
        <button
          onClick={() => navigate(-1)}
          className="absolute top-4 left-4 bg-black/50 text-white p-2 rounded-full hover:bg-black/70 transition"
        >
          <svg className="w-5 h-5" fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
            <path strokeLinecap="round" strokeLinejoin="round" d="M15 19l-7-7 7-7" />
          </svg>
        </button>
      </div>

      {/* Details */}
      <div className="relative z-10 -mt-32 px-6 md:px-10 flex gap-8 items-start">
        {/* Poster */}
        <div className="hidden md:block flex-shrink-0 w-48 rounded-xl overflow-hidden shadow-2xl">
          {posterSrc ? (
            <img src={posterSrc} alt={title.title} className="w-full" />
          ) : (
            <div className="poster-card bg-cinema-card flex items-center justify-center text-cinema-muted text-xs text-center p-2">{title.title}</div>
          )}
        </div>

        {/* Info */}
        <div className="flex-1 pt-24 md:pt-0">
          <div className="flex items-center gap-3 mb-2">
            <span className="text-cinema-accent text-sm font-semibold uppercase">{title.type}</span>
            {title.releaseDate && <span className="text-cinema-muted text-sm">{title.releaseDate.substring(0, 4)}</span>}
            {title.voteAverage > 0 && (
              <span className="text-cinema-gold text-sm">★ {title.voteAverage.toFixed(1)}</span>
            )}
          </div>
          <h1 className="text-3xl md:text-4xl font-bold text-white mb-4">{title.title}</h1>

          {title.overview && (
            <p className="text-cinema-muted leading-relaxed mb-6 max-w-2xl">{title.overview}</p>
          )}
          {!title.overview && (
            <p className="text-cinema-muted mb-6 italic">{t('title.noOverview')}</p>
          )}

          <WhereToWatch type={title.type} externalId={title.externalId} onServer={isAvailable} />

          {/* Actions */}
          <div className="flex gap-3 flex-wrap mb-8">
            {isAvailable && offline ? (
              <p className="text-cinema-muted text-sm">{t('offline.play')}</p>
            ) : isAvailable ? (
              <button
                onClick={handlePlay}
                data-focusable="true"
                className="flex items-center gap-2 bg-white text-black font-bold px-6 py-3 rounded-lg hover:bg-gray-200 transition focus:outline-none focus:ring-2 focus:ring-white"
              >
                <svg className="w-5 h-5" fill="currentColor" viewBox="0 0 24 24"><path d="M8 5v14l11-7z" /></svg>
                {t('action.play')}
              </button>
            ) : title.status === 'REQUESTED' && offline ? (
              <p className="text-yellow-300 text-sm">⏳ {t('status.requested')}</p>
            ) : (
              <>
                <button
                  ref={request}
                  onClick={handleRequest}
                  aria-disabled={requesting}
                  data-focusable="true"
                  className="flex items-center gap-2 bg-cinema-accent text-white font-bold px-6 py-3 rounded-lg hover:bg-cinema-accent-hover transition"
                >
                  {t('action.request')}
                </button>
                <p className="w-full text-cinema-muted text-sm mt-1">{t('title.unavailableMessage')}</p>
                {error && <p className="w-full text-red-400 text-sm">{error}</p>}
              </>
            )}
          </div>

          {/* Media files / Episodes */}
          {isAvailable && title.mediaFiles?.length > 0 && (
            <div className="mb-6">
              {title.type === 'SERIES' ? (() => {
                const bySeasonMap: Record<number, any[]> = {}
                for (const mf of title.mediaFiles) {
                  const s = mf.seasonNumber ?? 0
                  if (!bySeasonMap[s]) bySeasonMap[s] = []
                  bySeasonMap[s].push(mf)
                }
                return Object.entries(bySeasonMap)
                  .sort(([a], [b]) => Number(a) - Number(b))
                  .map(([season, eps]) => (
                    <div key={season} className="mb-5">
                      <h3 className="text-sm font-semibold text-cinema-muted uppercase mb-2">
                        {Number(season) > 0
                          ? t('title.seasonLabel', { number: season })
                          : t('title.episodes')}
                      </h3>
                      {[...eps]
                        .sort((a, b) => (a.episodeNumber ?? 0) - (b.episodeNumber ?? 0))
                        .map((mf: any) => (
                          <div key={mf.id} className="bg-cinema-card rounded-lg px-4 py-3 mb-2 flex items-center justify-between">
                            <div>
                              <span className="text-white text-sm font-medium">
                                {mf.episodeNumber != null ? `E${mf.episodeNumber}` : ''}
                                {mf.episodeTitle ? ` — ${mf.episodeTitle}` : ''}
                                {!mf.episodeTitle && mf.episodeNumber == null ? mf.path?.split(/[\\/]/).pop() : ''}
                              </span>
                              {mf.durationSec > 0 && (
                                <span className="text-cinema-muted text-xs ml-2">{Math.floor(mf.durationSec / 60)} min</span>
                              )}
                            </div>
                            <button
                              onClick={() => navigate(`/watch/${mf.id}`, { state: { titleId: title.id } })}
                              className="bg-white text-black text-xs font-semibold px-3 py-1 rounded-full hover:bg-gray-200 transition"
                            >
                              {t('action.play')}
                            </button>
                          </div>
                        ))}
                    </div>
                  ))
              })() : (
                <>
                  <h3 className="text-sm font-semibold text-cinema-muted uppercase mb-3">{t('title.files')}</h3>
                  {title.mediaFiles.map((mf: any) => (
                    <div key={mf.id} className="bg-cinema-card rounded-lg px-4 py-3 mb-2 flex items-center justify-between">
                      <div>
                        <span className="text-white text-sm">{mf.path?.split(/[\\/]/).pop()}</span>
                        {mf.width > 0 && (
                          <span className="text-cinema-muted text-xs ml-2">{mf.width}×{mf.height} · {Math.floor(mf.durationSec / 60)} min</span>
                        )}
                      </div>
                      <button
                        onClick={() => navigate(`/watch/${mf.id}`, { state: { titleId: title.id } })}
                        className="bg-white text-black text-xs font-semibold px-3 py-1 rounded-full hover:bg-gray-200 transition"
                      >
                        {t('action.play')}
                      </button>
                    </div>
                  ))}
                </>
              )}
            </div>
          )}
        </div>
      </div>

    </div>
  )
}
