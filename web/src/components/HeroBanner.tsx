import React from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router-dom'
import type { TitleCard } from '../api/catalogApi'
import { offline } from '../offline/bridge'

const TMDB_BACKDROP = '/posters/tmdb/w1280'

interface Props {
  title: TitleCard
  onRequest?: () => void
}

export default function HeroBanner({ title, onRequest }: Props) {
  const { t } = useTranslation()
  const navigate = useNavigate()

  const backdropSrc = title.backdropPath
    ? (title.backdropPath.startsWith('http') ? title.backdropPath : TMDB_BACKDROP + title.backdropPath)
    : null

  const handlePlay = () => {
    if (title.id) navigate(`/title/${title.id}`)
  }

  const handleRequest = () => {
    if (onRequest) onRequest()
  }

  return (
    <div className="relative w-full h-[60vh] min-h-[400px] overflow-hidden">
      {/* Backdrop */}
      {backdropSrc ? (
        <img
          src={backdropSrc}
          alt={title.title}
          className="absolute inset-0 w-full h-full object-cover"
        />
      ) : (
        <div className="absolute inset-0 bg-cinema-card" />
      )}

      {/* Gradients */}
      <div className="absolute inset-0 bg-gradient-hero" />
      <div className="absolute inset-0 bg-gradient-bottom" />

      {/* Content */}
      <div className="relative z-10 flex flex-col justify-end h-full px-6 md:px-12 pb-12">
        <div className="max-w-2xl animate-slide-up">
          <span className="text-cinema-accent text-sm font-semibold uppercase tracking-wider">
            {t(`common.${title.type === 'MOVIE' ? 'movie' : 'series'}` as any, title.type)}
          </span>
          <h1 className="text-4xl md:text-5xl font-bold text-white mt-2 mb-3 leading-tight">
            {title.title}
          </h1>
          {title.overview && (
            <p className="text-cinema-muted text-base leading-relaxed line-clamp-3 mb-6">
              {title.overview}
            </p>
          )}
          <div className="flex gap-3 flex-wrap">
            {title.status === 'AVAILABLE' ? (
              !offline && <button
                onClick={handlePlay}
                data-focusable="true"
                className="flex items-center gap-2 bg-white text-black font-bold px-6 py-3 rounded-lg hover:bg-gray-200 transition focus:outline-none focus:ring-2 focus:ring-white"
              >
                <svg className="w-5 h-5" fill="currentColor" viewBox="0 0 24 24">
                  <path d="M8 5v14l11-7z" />
                </svg>
                {t('action.play')}
              </button>
            ) : (
              <button
                onClick={handleRequest}
                data-focusable="true"
                className="flex items-center gap-2 bg-cinema-accent text-white font-bold px-6 py-3 rounded-lg hover:bg-cinema-accent-hover transition focus:outline-none focus:ring-2 focus:ring-cinema-accent"
              >
                {t('action.request')}
              </button>
            )}
            {title.id && (
              <button
                onClick={() => navigate(`/title/${title.id}`)}
                data-focusable="true"
                className="flex items-center gap-2 bg-white/10 text-white font-semibold px-6 py-3 rounded-lg hover:bg-white/20 backdrop-blur-sm transition focus:outline-none focus:ring-2 focus:ring-white/50"
              >
                <svg className="w-5 h-5" fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
                  <path strokeLinecap="round" strokeLinejoin="round" d="M13 16h-1v-4h-1m1-4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z" />
                </svg>
                Info
              </button>
            )}
          </div>
        </div>
      </div>
    </div>
  )
}
