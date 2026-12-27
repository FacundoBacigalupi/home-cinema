import React, { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { catalogApi, TitleCard } from '../../api/catalogApi'
import { MediaFileItem, mediaApi } from '../../api/mediaApi'
import { errorText } from './errorText'
import { input, primary, secondary } from './styles'

/** "Show.S01E02.1080p.mkv" suggests the search "Show", season 1, episode 2. */
function guess(name: string) {
  const base = name.replace(/\.[^.]+$/, '').replace(/[._]+/g, ' ')
  const episode = /[Ss](\d{1,2}) ?[Ee](\d{1,2})|\b(\d{1,2})x(\d{2})\b/.exec(base)
  const year = /[ ([](19|20)\d{2}\b/.exec(base)
  const end = episode ? episode.index : year ? year.index : base.length
  return {
    query: base.slice(0, end).replace(/[-([ ]+$/, '') || base,
    series: !!episode,
    season: episode ? String(Number(episode[1] || episode[3])) : '1',
    episode: episode ? String(Number(episode[2] || episode[4])) : '1',
  }
}

export default function IdentifyDialog({ file, onClose, onDone }: {
  file: MediaFileItem
  onClose: () => void
  onDone: () => void
}) {
  const { t, i18n } = useTranslation()
  const [initial] = useState(() => guess(file.name))
  const [series, setSeries] = useState(initial.series)
  const [query, setQuery] = useState(initial.query)
  const [season, setSeason] = useState(initial.season)
  const [episode, setEpisode] = useState(initial.episode)
  const [results, setResults] = useState<TitleCard[] | null>(null)
  const [busy, setBusy] = useState(false)
  const [problem, setProblem] = useState('')

  const search = async (event: React.FormEvent) => {
    event.preventDefault()
    setBusy(true)
    setProblem('')
    try {
      const res = await catalogApi.search(query, series ? 'tv' : 'movie', i18n.language === 'es' ? 'es-ES' : 'en-US')
      const wanted = series ? 'SERIES' : 'MOVIE'
      setResults((res.data.results as TitleCard[]).filter(r => r.type === wanted && r.externalId))
    } catch (error) {
      setProblem(errorText(t, error))
    }
    setBusy(false)
  }

  const choose = async (result: TitleCard) => {
    setBusy(true)
    setProblem('')
    try {
      await mediaApi.identify(file.id, {
        externalId: String(result.externalId),
        type: result.type,
        season: series ? Number(season) : undefined,
        episode: series ? Number(episode) : undefined,
      })
      onDone()
    } catch (error) {
      setProblem(errorText(t, error))
      setBusy(false)
    }
  }

  return (
    <div role="dialog" aria-modal="true" aria-label={t('media.identify')}
      className="fixed inset-0 z-[60] bg-black/80 flex items-start justify-center p-4 overflow-y-auto">
      <div className="bg-cinema-surface rounded-2xl p-6 w-full max-w-xl my-8">
        <div className="flex justify-between gap-4 mb-4">
          <div className="min-w-0">
            <h2 className="font-semibold text-white">{t('media.identify')}</h2>
            <p className="text-cinema-muted text-xs break-all">{file.name}</p>
          </div>
          <button type="button" onClick={onClose} className={secondary}>{t('media.close')}</button>
        </div>

        <div className="flex flex-wrap gap-2 mb-3">
          {[false, true].map(value => (
            <button key={String(value)} type="button" aria-pressed={series === value}
              onClick={() => { setSeries(value); setResults(null) }}
              className={series === value ? primary : secondary}>
              {t(`media.kind.${value ? 'series' : 'movie'}`)}
            </button>
          ))}
          {series && (
            <>
              <label className="text-cinema-muted text-sm flex items-center gap-1">
                {t('media.season')}
                <input type="number" min={0} value={season} onChange={e => setSeason(e.target.value)} className={`${input} w-20`} />
              </label>
              <label className="text-cinema-muted text-sm flex items-center gap-1">
                {t('media.episode')}
                <input type="number" min={1} value={episode} onChange={e => setEpisode(e.target.value)} className={`${input} w-20`} />
              </label>
            </>
          )}
        </div>

        <form onSubmit={search} className="flex gap-2 mb-3">
          <input type="text" value={query} onChange={e => setQuery(e.target.value)}
            aria-label={t('media.searchName')} placeholder={t('media.searchName')} className={`${input} flex-1 min-w-0`} />
          <button type="submit" disabled={busy || !query.trim()} className={primary}>{t('media.search')}</button>
        </form>

        {problem && <p role="alert" className="text-red-400 text-sm mb-3">{problem}</p>}
        {results && results.length === 0 && <p className="text-cinema-muted text-sm">{t('media.noResults')}</p>}
        <ul className="space-y-2">
          {results?.map(result => (
            <li key={String(result.externalId)}>
              <button type="button" disabled={busy} onClick={() => choose(result)}
                className="w-full flex items-center gap-3 text-left p-2 rounded-lg bg-cinema-card hover:bg-cinema-border">
                {result.posterPath && <img src={`/posters/tmdb/w92${result.posterPath}`} alt="" className="w-10 rounded" />}
                <span className="text-white text-sm">
                  {result.title} <span className="text-cinema-muted">{result.releaseDate?.slice(0, 4)}</span>
                </span>
              </button>
            </li>
          ))}
        </ul>
      </div>
    </div>
  )
}
