import React, { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { playbackApi, type ContinueItem } from '../../api/playbackApi'

export default function ContinueWatchingRow() {
  const { t } = useTranslation()
  const [items, setItems] = useState<ContinueItem[]>([])

  useEffect(() => {
    playbackApi.getContinueWatching().then(res => setItems(res.data)).catch(() => {})
  }, [])

  if (items.length === 0) return null

  return (
    <section className="px-6 md:px-10 mb-6">
      <h2 className="text-lg font-semibold text-white mb-3">{t('home.continueWatching')}</h2>
      <ul className="flex gap-3 overflow-x-auto pb-2">
        {items.map(item => {
          const image = item.backdropPath || item.posterPath
          return (
            <li key={item.mediaFileId} className="flex-shrink-0 w-56">
              <Link to={`/watch/${item.mediaFileId}`} data-focusable="true"
                className="block rounded-lg overflow-hidden bg-cinema-surface border-2 border-transparent hover:border-white focus:border-white">
                <div className="h-28 bg-cinema-card flex items-center justify-center">
                  {image
                    ? <img src={`/posters/tmdb/w342${image}`} alt="" className="w-full h-28 object-cover" />
                    : <span aria-hidden="true" className="text-cinema-accent text-3xl">▶</span>}
                </div>
                <div className="h-1 bg-cinema-border">
                  <div className="h-1 bg-cinema-accent" style={{ width: `${Math.min(100, item.progressPercent)}%` }} />
                </div>
                <p className="text-white text-sm px-2 py-2 truncate">
                  {item.titleName}
                  {item.season !== undefined && <span className="text-cinema-muted"> · S{item.season}E{item.episode}</span>}
                </p>
              </Link>
            </li>
          )
        })}
      </ul>
    </section>
  )
}
