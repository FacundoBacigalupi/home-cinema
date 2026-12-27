import React, { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import { libraryApi } from '../../api/libraryApi'
import { mediaApi } from '../../api/mediaApi'
import ConfirmDialog from '../../components/ConfirmDialog'
import PosterCard from '../../components/PosterCard'
import { offline } from '../../offline/bridge'
import TitlePreviewModal from '../catalog/TitlePreviewModal'
import type { TitleCard } from '../../api/catalogApi'

export default function LibraryPage() {
  const { t } = useTranslation()
  const [titles, setTitles] = useState<TitleCard[]>([])
  const [loading, setLoading] = useState(true)
  const [unmatched, setUnmatched] = useState<{ id: number; path: string }[]>([])
  const [typeFilter, setTypeFilter] = useState<'all' | 'MOVIE' | 'SERIES'>('all')
  const [scanning, setScanning] = useState(false)
  const [previewTitle, setPreviewTitle] = useState<TitleCard | null>(null)
  const [deleting, setDeleting] = useState<{ name: string; series: boolean; run: () => Promise<unknown> } | null>(null)
  const [deleteFailed, setDeleteFailed] = useState(false)

  const load = () => {
    libraryApi.getTitles()
      .then(res => setTitles(res.data as TitleCard[]))
      .catch(() => {})
      .finally(() => setLoading(false))
    libraryApi.getUnmatched()
      .then(res => setUnmatched(res.data as { id: number; path: string }[]))
      .catch(() => {})
  }

  const erase = async (run: () => Promise<unknown>) => {
    setDeleting(null)
    setDeleteFailed(false)
    try {
      await run()
    } catch {
      setDeleteFailed(true)
    }
    load()
  }

  const fileName = (path: string) => path.split(/[\\/]/).pop() || path
  const deleteButton = 'bg-cinema-surface border border-cinema-border text-red-400 hover:border-red-400 rounded-lg px-3 py-1.5 text-sm transition'

  useEffect(load, [])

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
        {!offline && <button
          onClick={handleRescan}
          disabled={scanning}
          className="flex items-center gap-2 bg-cinema-surface border border-cinema-border text-cinema-muted px-4 py-2 rounded-lg text-sm hover:text-white hover:border-white transition disabled:opacity-50"
        >
          <svg className={`w-4 h-4 ${scanning ? 'animate-spin' : ''}`} fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
            <path strokeLinecap="round" strokeLinejoin="round" d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15" />
          </svg>
          {scanning ? t('admin.scanning') : t('action.rescan')}
        </button>}
      </div>

      {deleteFailed && <p role="alert" className="text-red-400 text-sm mb-4">{t('library.deleteFailed')}</p>}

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
      ) : filtered.length === 0 && unmatched.length > 0 ? null : filtered.length === 0 ? (
        <div className="text-center py-20 text-cinema-muted">
          <div className="text-6xl mb-4">🎬</div>
          <p>{t('library.empty')}</p>
        </div>
      ) : (
        <div className="grid grid-cols-3 sm:grid-cols-4 md:grid-cols-5 lg:grid-cols-6 xl:grid-cols-8 gap-4">
          {filtered.map(title => (
            <div key={title.id} className="flex flex-col gap-2">
              <PosterCard title={title} onPreview={setPreviewTitle} className="!w-full" />
              {!offline && title.id !== null && (
                <button type="button" data-focusable="true" className={deleteButton}
                  aria-label={`${t('library.delete')}: ${title.title}`}
                  onClick={() => setDeleting({ name: title.title, series: title.type === 'SERIES', run: () => libraryApi.removeTitle(title.id!) })}>
                  {t('library.delete')}
                </button>
              )}
            </div>
          ))}
        </div>
      )}
      {unmatched.length > 0 && typeFilter === 'all' && (
        <section className="mt-8">
          <h2 className="text-lg font-semibold text-white mb-3">{t('library.unidentified')}</h2>
          <ul className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
            {unmatched.map(file => (
              <li key={file.id} className="flex items-stretch gap-2">
                <Link to={`/watch/${file.id}`} data-focusable="true"
                  className="flex flex-1 min-w-0 items-center gap-3 h-full bg-cinema-surface border border-cinema-border hover:border-white rounded-lg p-4">
                  <span aria-hidden="true" className="text-cinema-accent text-xl">▶</span>
                  <span className="text-white text-sm break-all">{fileName(file.path)}</span>
                </Link>
                {!offline && (
                  <button type="button" data-focusable="true" className={deleteButton}
                    aria-label={`${t('library.delete')}: ${fileName(file.path)}`}
                    onClick={() => setDeleting({ name: fileName(file.path), series: false, run: () => mediaApi.remove(file.id) })}>
                    {t('library.delete')}
                  </button>
                )}
              </li>
            ))}
          </ul>
        </section>
      )}
      {deleting && (
        <ConfirmDialog
          message={t(deleting.series ? 'library.confirmDeleteSeries' : 'library.confirmDelete', { title: deleting.name })}
          confirm={t('library.delete')}
          onConfirm={() => erase(deleting.run)}
          onCancel={() => setDeleting(null)}
        />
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
