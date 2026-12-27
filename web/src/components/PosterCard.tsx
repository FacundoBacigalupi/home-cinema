import React from 'react'
import clsx from 'clsx'
import type { TitleCard } from '../api/catalogApi'

const TMDB_POSTER = '/posters/tmdb/w185'

interface Props {
  title: TitleCard
  onPreview: (title: TitleCard) => void
  focusable?: boolean
  className?: string
}

const STATUS_ICON: Record<string, { icon: string; color: string }> = {
  AVAILABLE:  { icon: '▶', color: 'text-green-400' },
  REQUESTED:  { icon: '⏳', color: 'text-yellow-400' },
  PROCESSING: { icon: '⋯',  color: 'text-blue-400' },
  FAILED:     { icon: '✕',  color: 'text-red-400' },
}

export default function PosterCard({ title, onPreview, focusable = true, className }: Props) {
  const posterSrc = title.posterPath
    ? (title.posterPath.startsWith('http') ? title.posterPath : TMDB_POSTER + title.posterPath)
    : null

  const statusInfo = STATUS_ICON[title.status]

  return (
    <div
      role="button"
      tabIndex={focusable ? 0 : -1}
      data-focusable={focusable ? 'true' : undefined}
      onClick={() => onPreview(title)}
      onKeyDown={e => {
        if (e.key !== 'Enter' && e.key !== ' ') return
        // Otherwise the same press would also act on the button the dialog focuses.
        e.preventDefault()
        if (!e.repeat) onPreview(title)
      }}
      aria-label={title.title}
      className={clsx(
        'group relative flex-shrink-0 w-44 cursor-pointer rounded-lg',
        'transition-all duration-200 hover:scale-105 hover:z-10',
        'hover:ring-2 hover:ring-cinema-accent',
        'focus:outline-none focus:ring-2 focus:ring-cinema-accent focus:scale-105 focus:z-10',
        'no-select',
        className
      )}
    >
      {/* Poster image */}
      <div className="poster-card bg-cinema-card rounded-lg overflow-hidden">
        {posterSrc ? (
          <img
            src={posterSrc}
            alt={title.title}
            loading="lazy"
            className="w-full h-full object-cover"
          />
        ) : (
          <div className="w-full h-full flex items-center justify-center text-cinema-muted text-xs text-center p-2">
            {title.title}
          </div>
        )}
      </div>

      {/* Gradient overlay on hover */}
      <div className="absolute inset-0 rounded-lg bg-gradient-to-t from-black/80 via-transparent to-transparent opacity-0 group-hover:opacity-100 transition-opacity duration-200 pointer-events-none" />

      {/* Status icon — only for non-NOT_AVAILABLE */}
      {statusInfo && (
        <div className={clsx('absolute top-1.5 left-1.5 text-[10px] font-bold', statusInfo.color)}>
          {statusInfo.icon}
        </div>
      )}

      {/* Rating */}
      {(title.voteAverage ?? 0) > 0 && (
        <div className="absolute top-1.5 right-1.5 bg-black/70 text-cinema-gold text-[10px] font-bold px-1 py-0.5 rounded">
          ★ {(title.voteAverage ?? 0).toFixed(1)}
        </div>
      )}

      {/* Title on hover */}
      <div className="absolute bottom-0 left-0 right-0 p-2 opacity-0 group-hover:opacity-100 transition-opacity duration-200 pointer-events-none">
        <p className="text-xs font-semibold text-white line-clamp-2 leading-tight">{title.title}</p>
        {title.releaseDate && (
          <p className="text-[10px] text-cinema-muted mt-0.5">{title.releaseDate.substring(0, 4)}</p>
        )}
      </div>
    </div>
  )
}
