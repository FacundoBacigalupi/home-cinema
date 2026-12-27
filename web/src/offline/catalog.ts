/**
 * Answers the web app's API calls without the server: the catalog comes straight from TMDb, the
 * library and requests from the copy the TV app keeps, and new requests wait in the app.
 */
import type { AxiosAdapter, AxiosResponse, InternalAxiosRequestConfig } from 'axios'
import type { HomeData, TitleCard, WatchProviders } from '../api/catalogApi'
import type { Bridge } from './bridge'

const TMDB = 'https://api.themoviedb.org/3'

interface Config {
  key: string
  region: string
  library?: TitleCard[]
  requested?: TitleCard[]
}

interface Pending {
  externalId: string
  type: TitleCard['type']
  title: string
  overview?: string
  releaseDate?: string
  posterPath?: string
  backdropPath?: string
  voteAverage?: number
}

type Kind = 'movie' | 'tv'

/** A response the caller sees as an HTTP error. */
class HttpError extends Error {
  constructor(public status: number) {
    super(`Status ${status}`)
  }
}

export function offlineCatalog(bridge: Bridge): AxiosAdapter {
  const config: Config = JSON.parse(bridge.config())
  // The app may hold entries written by older versions.
  const stored = (list?: TitleCard[]) => (list || []).filter(card => !!card && typeof card === 'object')
  const library = stored(config.library)
  const requested = stored(config.requested)
  /** Cards already shown, so that a request keeps its poster and description. */
  const seen = new Map<string, TitleCard>()
  const keyOf = (type: string, externalId: string) => `${type}:${externalId}`

  const pending = (): Pending[] => JSON.parse(bridge.pending())

  /** Requests made here have no number from the server; a negative one keeps them apart. */
  const localId = (entry: Pending) => -(Number(entry.externalId) * 2 + (entry.type === 'SERIES' ? 1 : 0))

  const pendingCard = (entry: Pending): TitleCard => ({
    ...entry, id: localId(entry), provider: 'tmdb', status: 'REQUESTED',
  })

  const known = (type: string, externalId: string): TitleCard | undefined => {
    const owned = library.find(card => card.type === type && card.externalId === externalId)
    if (owned) return owned
    const waiting = pending().find(entry => entry.type === type && entry.externalId === externalId)
    if (waiting) return pendingCard(waiting)
    return requested.find(card => card.type === type && card.externalId === externalId)
  }

  const requestedCards = (): TitleCard[] => {
    const waiting = pending().map(pendingCard)
    const already = new Set(waiting.map(card => keyOf(card.type, card.externalId)))
    // Those the server already has can only be removed with it, hence no id.
    return waiting.concat(requested
      .filter(card => !already.has(keyOf(card.type, card.externalId)))
      .map(card => ({ ...card, id: null, status: 'REQUESTED' as const })))
  }

  const card = (item: any, kind: Kind): TitleCard => {
    const type = kind === 'movie' ? 'MOVIE' : 'SERIES'
    const externalId = String(item.id)
    const fresh: TitleCard = {
      id: null,
      externalId,
      provider: 'tmdb',
      type,
      title: item.title || item.name || '',
      originalTitle: item.original_title || item.original_name || '',
      overview: item.overview || '',
      releaseDate: item.release_date || item.first_air_date || '',
      posterPath: item.poster_path || '',
      backdropPath: item.backdrop_path || '',
      voteAverage: item.vote_average || 0,
      status: 'NOT_AVAILABLE',
    }
    const local = known(type, externalId)
    const result = local ? { ...fresh, id: local.id, status: local.status } : fresh
    seen.set(keyOf(type, externalId), result)
    return result
  }

  const tmdb = async (path: string, params: Record<string, string | number>): Promise<any> => {
    const query = Object.entries({ api_key: config.key, ...params })
      .map(([name, value]) => `${name}=${encodeURIComponent(value)}`)
      .join('&')
    const response = await window.fetch(`${TMDB}${path}?${query}`)
    if (!response.ok) throw new HttpError(response.status)
    return response.json()
  }

  const list = async (kind: Kind, path: string, params: Record<string, string | number>) =>
    ((await tmdb(path, params)).results || []).map((item: any) => card(item, kind)) as TitleCard[]

  const home = async (lang: string, limit: number): Promise<HomeData> => {
    const today = new Date()
    const later = new Date(today.getFullYear(), today.getMonth() + 9, today.getDate())
    const day = (date: Date) => date.toISOString().slice(0, 10)
    const genre = (kind: Kind, id: number) =>
      [kind, `/discover/${kind}`, { with_genres: id, sort_by: 'popularity.desc' }] as const

    // The same rows the server builds.
    const rows: [keyof HomeData, readonly [Kind, string, Record<string, string | number>]][] = [
      ['newMovies', ['movie', '/movie/now_playing', {}]],
      ['newSeries', ['tv', '/tv/on_the_air', {}]],
      ['popularMovies', ['movie', '/movie/popular', {}]],
      ['popularSeries', ['tv', '/tv/popular', {}]],
      ['trendingMovies', ['movie', '/trending/movie/week', {}]],
      ['trendingSeries', ['tv', '/trending/tv/week', {}]],
      ['actionMovies', genre('movie', 28)],
      ['comedyMovies', genre('movie', 35)],
      ['scifiMovies', genre('movie', 878)],
      ['horrorMovies', genre('movie', 27)],
      ['thrillerMovies', genre('movie', 53)],
      ['dramaSeries', genre('tv', 18)],
      ['animeSeries', genre('tv', 16)],
      ['crimeSeries', genre('tv', 80)],
      ['topUruguay', ['movie', '/movie/popular', { region: 'UY' }]],
      ['topUruguayTv', ['tv', '/tv/popular', { region: 'UY' }]],
      ['upcomingMovies', ['movie', '/movie/upcoming', {}]],
      ['upcomingSeries', ['tv', '/discover/tv', {
        sort_by: 'popularity.desc', 'first_air_date.gte': day(today), 'first_air_date.lte': day(later),
      }]],
    ]

    let failures = 0
    const data: HomeData = {
      availableMovies: library.filter(c => c.type === 'MOVIE' && c.status === 'AVAILABLE').slice(0, limit),
      availableSeries: library.filter(c => c.type === 'SERIES' && c.status === 'AVAILABLE').slice(0, limit),
      requestedByUsers: requestedCards().slice(0, limit),
    }
    await Promise.all(rows.map(async ([name, [kind, path, params]]) => {
      try {
        const cards = await list(kind, path, { language: lang, ...params })
        data[name] = cards.slice(0, limit)
      } catch {
        failures++
        data[name] = []
      }
    }))
    if (failures === rows.length && !library.length) throw new HttpError(503)
    return data
  }

  const search = async (query: string, type: string, lang: string) => {
    const text = query.trim().toLowerCase()
    const owned = library.filter(c => c.title.toLowerCase().indexOf(text) >= 0)
    const path = type === 'movie' || type === 'tv' ? type : 'multi'
    const found = ((await tmdb(`/search/${path}`, { query, language: lang })).results || [])
      .filter((item: any) => item.media_type !== 'person')
      .map((item: any) => card(item, path !== 'multi' ? path : item.media_type === 'tv' ? 'tv' : 'movie'))
    const results = new Map<string, TitleCard>()
    owned.concat(found).forEach(c => results.set(keyOf(c.type, c.externalId), c))
    return { results: Array.from(results.values()), query }
  }

  const discover = async (lang: string, limit: number, mediaType: string) => {
    const kinds: Kind[] = mediaType === 'movie' || mediaType === 'tv' ? [mediaType] : ['movie', 'tv']
    const pages = Math.ceil(limit / (20 * kinds.length))
    const calls: Promise<TitleCard[]>[] = []
    kinds.forEach(kind => {
      for (let i = 0; i < pages; i++) {
        calls.push(list(kind, `/discover/${kind}`, {
          language: lang, sort_by: 'vote_count.desc', 'vote_count.gte': 500, 'vote_average.gte': 6.5,
          page: 1 + Math.floor(Math.random() * (kind === 'movie' ? 200 : 55)),
        }))
      }
    })
    const found = await Promise.all(calls)
    return found.reduce((all, some) => all.concat(some), [] as TitleCard[])
      .sort(() => Math.random() - 0.5)
      .slice(0, limit)
  }

  const providers = async (type: string, externalId: string): Promise<WatchProviders> => {
    const kind = type === 'MOVIE' ? 'movie' : 'tv'
    const country = (await tmdb(`/${kind}/${externalId}/watch/providers`, {})).results?.[config.region] || {}
    const services = (...groups: string[]) => {
      const byName = new Map<string, string>()
      groups.forEach(group => (country[group] || []).forEach((p: any) => {
        if (p.provider_name && !byName.has(p.provider_name)) byName.set(p.provider_name, p.logo_path || '')
      }))
      return Array.from(byName, ([name, logoPath]) => ({ name, logoPath }))
    }
    return {
      region: config.region,
      link: null,
      stream: services('flatrate', 'free', 'ads'),
      rent: services('rent'),
      buy: services('buy'),
    }
  }

  const titleDetail = (id: number) => {
    const found = library.find(c => c.id === id)
      || pending().map(pendingCard).find(c => c.id === id)
    if (!found) throw new HttpError(404)
    return { ...found, mediaFiles: [] }
  }

  const answer = async (request: InternalAxiosRequestConfig): Promise<unknown> => {
    const method = (request.method || 'get').toLowerCase()
    const path = request.url || ''
    const params: any = request.params || {}
    const lang: string = params.lang || 'es-ES'
    let match: RegExpExecArray | null

    if (method === 'get') {
      if (path === '/catalog/home') return home(lang, Number(params.limit) || 20)
      if (path === '/catalog/search') return search(String(params.q || ''), params.type, lang)
      if (path === '/catalog/discover') return discover(lang, Number(params.limit) || 50, params.mediaType)
      if (path === '/catalog/providers') return providers(params.type, params.externalId)
      if (path === '/catalog/requested') return requestedCards()
      if ((match = /^\/catalog\/titles\/(-?\d+)$/.exec(path))) return titleDetail(Number(match[1]))
      if (path === '/library/titles') return library
      if (path === '/library/unmatched' || path === '/playback/continue-watching') return []
    }
    if (method === 'post' && path === '/requests') {
      const body = typeof request.data === 'string' ? JSON.parse(request.data) : request.data
      const shown = seen.get(keyOf(body.type, body.externalId))
      bridge.add(JSON.stringify({
        externalId: body.externalId,
        type: body.type,
        title: body.title,
        overview: shown?.overview,
        releaseDate: shown?.releaseDate,
        posterPath: shown?.posterPath,
        backdropPath: shown?.backdropPath,
        voteAverage: shown?.voteAverage,
      }))
      return {}
    }
    if (method === 'delete' && (match = /^\/requests\/title\/(-\d+)$/.exec(path))) {
      const id = Number(match[1])
      const entry = pending().find(item => localId(item) === id)
      if (entry) bridge.remove(entry.externalId, entry.type)
      return {}
    }
    throw new HttpError(503)
  }

  return async request => {
    const response = (status: number, data: unknown): AxiosResponse => ({
      data, status, statusText: String(status), headers: {}, config: request,
    })
    try {
      return response(200, await answer(request))
    } catch (error) {
      const status = error instanceof HttpError ? error.status : 503
      // Not the original error: a request address carries the TMDb key.
      return Promise.reject(Object.assign(new Error(`Status ${status}`), {
        config: request, response: response(status, {}),
      }))
    }
  }
}
