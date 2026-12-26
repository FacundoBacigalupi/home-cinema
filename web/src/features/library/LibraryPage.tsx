import React, { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { libraryApi } from '../../api/libraryApi'
import PosterCard from '../../components/PosterCard'
import TitlePreviewModal from '../catalog/TitlePreviewModal'
import type { TitleCard } from '../../api/catalogApi'

export default function LibraryPage() {
  const { t } = useTranslation()
  const [titles, setTitles] = useState<TitleCard[]>([])
  const [loading, setLoading] = useState(true)
  const [typeFilter, setTypeFilter] = useState<'all' | 'MOVIE' | 'SERIES'>('all')
  const [scanning, setScanning] = useState(false)
  const [previewTitle, setPreviewTitle] = useState<TitleCard | null>(null)

  useEffect(() => {
    libraryApi.getTitles()
      .then(res => setTitles(res.data as TitleCard[]))
      .catch(() => {})
      .finally(() => setLoading(false))
  }, [])

  const filtered = typeFilter === 'all' ? titles : titles.filter(t => t.type === typeFilter)

  const handleRescan = async () => {
    setScanning(true)
    try {
      await libraryApi.triggerScan()
      setTimeout(() => {
        libraryApi.getTitles().then(res => setTitles(res.data as TitleCard[])).catch(() => {})
        setScanning(false)
      }, 3000)
    } catch {
      setScanning(false)
    }
  }

  return (
    <div className="min-h-screen bg-cinema-bg px-6 md:px-10 pt-8 pb-20">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-2xl font-bold text-white">{t('library.title')}</h1>
        <button
          onClick={handleRescan}
          disabled={scanning}
          className="flex items-center gap-2 bg-cinema-surface border border-cinema-border text-cinema-muted px-4 py-2 rounded-lg text-sm hover:text-white hover:border-white transition disabled:opacity-50"
        >
          <svg className={`w-4 h-4 ${scanning ? 'animate-spin' : ''}`} fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
            <path strokeLinecap="round" strokeLinejoin="round" d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15" />
          </svg>
          {scanning ? t('admin.scanning') : t('action.rescan')}
        </button>
      </div>

      {/* Type filter */}
      <div className="flex gap-2 mb-6">
        {[
          { value: 'all', label: t('library.all') },
          { value: 'MOVIE', label: t('library.movies') },
          { value: 'SERIES', label: t('library.series') },
        ].map(({ value, label }) => (
          <button
            key={value}
            onClick={() => setTypeFilter(value as typeof typeFilter)}
            className={`px-4 py-1.5 rounded-full text-sm font-medium transition ${typeFilter === value ? 'bg-cinema-accent text-white' : 'bg-cinema-surface text-cinema-muted hover:text-white'}`}
          >
            {label}
          </button>
        ))}
      </div>

      {loading ? (
        <div className="grid grid-cols-3 sm:grid-cols-4 md:grid-cols-5 lg:grid-cols-6 xl:grid-cols-8 gap-4">
          {Array.from({ length: 12 }).map((_, i) => (
            <div key={i} className="poster-card rounded-lg skeleton" />
          ))}
        </div>
      ) : filtered.length === 0 ? (
        <div className="text-center py-20 text-cinema-muted">
          <div className="text-6xl mb-4">🎬</div>
          <p>{t('library.empty')}</p>
        </div>
      ) : (
        <div className="grid grid-cols-3 sm:grid-cols-4 md:grid-cols-5 lg:grid-cols-6 xl:grid-cols-8 gap-4">
          {filtered.map(title => (
            <PosterCard key={title.id} title={title} onPreview={setPreviewTitle} className="!w-full" />
          ))}
        </div>
      )}
      {previewTitle && (
        <TitlePreviewModal
          title={previewTitle}
          onClose={() => setPreviewTitle(null)}
        />
      )}
    </div>
  )
}
