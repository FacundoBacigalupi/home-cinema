import React, { useState, useEffect, useCallback } from 'react'
import { useTranslation } from 'react-i18next'
import { useSearchParams } from 'react-router-dom'
import { catalogApi, type TitleCard } from '../../api/catalogApi'
import PosterCard from '../../components/PosterCard'
import TitlePreviewModal from './TitlePreviewModal'

export default function SearchPage() {
  const { t, i18n } = useTranslation()
  const [searchParams, setSearchParams] = useSearchParams()
  const [query, setQuery] = useState(searchParams.get('q') || '')
  const [results, setResults] = useState<TitleCard[]>([])
  const [loading, setLoading] = useState(false)
  const [randomLoading, setRandomLoading] = useState(false)
  const [type, setType] = useState('all')
  const [previewTitle, setPreviewTitle] = useState<TitleCard | null>(null)
  const lang = i18n.language === 'es' ? 'es-ES' : 'en-US'

  const search = useCallback(async (q: string) => {
    if (!q.trim()) { setResults([]); return }
    setLoading(true)
    try {
      const res = await catalogApi.search(q, type, lang)
      setResults(res.data.results || [])
    } catch {
      setResults([])
    } finally {
      setLoading(false)
    }
  }, [type, lang])

  const handleRandom = async () => {
    setRandomLoading(true)
    setQuery('')
    setSearchParams({})
    try {
      const res = await catalogApi.discover(lang, 50, type)
      setResults(res.data || [])
    } catch {
      setResults([])
    } finally {
      setRandomLoading(false)
    }
  }

  useEffect(() => {
    const timer = setTimeout(() => { search(query) }, 400)
    return () => clearTimeout(timer)
  }, [query, search])

  const handleQueryChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    setQuery(e.target.value)
    setSearchParams(e.target.value ? { q: e.target.value } : {})
  }

  return (
    <div className="min-h-screen bg-cinema-bg px-6 md:px-10 pt-8 pb-20">
      {/* Search bar + Random button */}
      <div className="flex gap-3 max-w-2xl mx-auto mb-8">
        <div className="relative flex-1">
          <input
            type="text"
            value={query}
            onChange={handleQueryChange}
            autoFocus
            placeholder={t('search.placeholder')}
            className="w-full bg-cinema-surface border border-cinema-border text-white text-lg rounded-xl px-5 py-4 pl-12 focus:outline-none focus:ring-2 focus:ring-cinema-accent"
          />
          <svg className="absolute left-4 top-1/2 -translate-y-1/2 w-5 h-5 text-cinema-muted" fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
            <path strokeLinecap="round" strokeLinejoin="round" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
          </svg>
          {loading && (
            <div className="absolute right-4 top-1/2 -translate-y-1/2 w-5 h-5 border-2 border-cinema-accent border-t-transparent rounded-full animate-spin" />
          )}
        </div>
        <button
          onClick={handleRandom}
          disabled={randomLoading}
          title={t('search.random')}
          className="flex items-center gap-2 bg-cinema-surface border border-cinema-border text-cinema-muted hover:text-white hover:border-white disabled:opacity-50 px-5 rounded-xl transition font-medium text-sm flex-shrink-0"
        >
          {randomLoading
            ? <div className="w-4 h-4 border-2 border-current border-t-transparent rounded-full animate-spin" />
            : <svg className="w-5 h-5" fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15" />
              </svg>
          }
          {t('search.random')}
        </button>
      </div>

      {/* Type filter */}
      <div className="flex gap-2 max-w-2xl mx-auto mb-8">
        {(['all', 'movie', 'tv'] as const).map(t2 => (
          <button key={t2} onClick={() => setType(t2)}
            className={`px-4 py-1.5 rounded-full text-sm font-medium transition ${type === t2 ? 'bg-cinema-accent text-white' : 'bg-cinema-surface text-cinema-muted hover:text-white'}`}>
            {t(`search.type.${t2}` as any)}
          </button>
        ))}
      </div>

      {query && !loading && results.length === 0 && (
        <p className="text-center text-cinema-muted py-12">{t('search.noResults', { query })}</p>
      )}

      <div className="grid grid-cols-3 sm:grid-cols-4 md:grid-cols-5 lg:grid-cols-6 xl:grid-cols-8 gap-4">
        {results.map((r, i) => (
          <PosterCard
            key={r.id ?? `${r.externalId}_${i}`}
            title={r}
            onPreview={setPreviewTitle}
            className="!w-full"
          />
        ))}
      </div>

      {!query && results.length === 0 && !randomLoading && (
        <div className="text-center py-20 text-cinema-muted">
          <svg className="w-16 h-16 mx-auto mb-4 opacity-30" fill="none" stroke="currentColor" strokeWidth={1} viewBox="0 0 24 24">
            <path strokeLinecap="round" strokeLinejoin="round" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
          </svg>
          <p className="mb-4">{t('search.searchAll')}</p>
          <button onClick={handleRandom} className="inline-flex items-center gap-2 bg-cinema-accent hover:bg-cinema-accent-hover text-white font-semibold px-6 py-3 rounded-xl transition">
            <svg className="w-4 h-4" fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15" />
            </svg>
            {t('search.random')}
          </button>
        </div>
      )}

      {previewTitle && (
        <TitlePreviewModal
          title={previewTitle}
          onClose={() => setPreviewTitle(null)}
          onRequestSuccess={() => setPreviewTitle(null)}
        />
      )}
    </div>
  )
}
