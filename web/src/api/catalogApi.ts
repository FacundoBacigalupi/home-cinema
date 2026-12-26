import client from './client'

export interface TitleCard {
  id: number | null
  externalId: string
  provider: string
  type: 'MOVIE' | 'SERIES'
  title: string
  originalTitle?: string
  overview?: string
  releaseDate?: string
  posterPath?: string
  backdropPath?: string
  voteAverage?: number
  status: 'AVAILABLE' | 'NOT_AVAILABLE' | 'REQUESTED' | 'PROCESSING' | 'FAILED' | 'UNMATCHED'
}

export interface HomeData {
  availableMovies?: TitleCard[]
  availableSeries?: TitleCard[]
  newMovies?: TitleCard[]
  newSeries?: TitleCard[]
  popularMovies?: TitleCard[]
  popularSeries?: TitleCard[]
  trendingMovies?: TitleCard[]
  trendingSeries?: TitleCard[]
  actionMovies?: TitleCard[]
  comedyMovies?: TitleCard[]
  scifiMovies?: TitleCard[]
  horrorMovies?: TitleCard[]
  thrillerMovies?: TitleCard[]
  dramaSeries?: TitleCard[]
  animeSeries?: TitleCard[]
  crimeSeries?: TitleCard[]
  topUruguay?: TitleCard[]
  topUruguayTv?: TitleCard[]
  upcomingMovies?: TitleCard[]
  upcomingSeries?: TitleCard[]
  requestedByUsers?: TitleCard[]
}

export interface StreamingService {
  name: string
  logoPath: string
}

export interface WatchProviders {
  region: string
  link: string | null
  stream: StreamingService[]
  rent: StreamingService[]
  buy: StreamingService[]
}

export const catalogApi = {
  getProviders: (type: string, externalId: string) =>
    client.get<WatchProviders>('/catalog/providers', { params: { type, externalId } }),

  getHome: (lang = 'en-US', contentMode = 'ALL', limit = 20) =>
    client.get<HomeData>('/catalog/home', { params: { lang, contentMode, limit } }),

  search: (q: string, type = 'all', lang = 'en-US', page = 1) =>
    client.get('/catalog/search', { params: { q, type, lang, page } }),

  getTitle: (id: number) =>
    client.get(`/catalog/titles/${id}`),

  getGenres: (lang = 'en-US') =>
    client.get('/catalog/genres', { params: { lang } }),

  getNewMovies: (lang = 'en-US') =>
    client.get('/catalog/new/movies', { params: { lang } }),

  getNewSeries: (lang = 'en-US') =>
    client.get('/catalog/new/series', { params: { lang } }),

  discover: (lang = 'en-US', limit = 50, mediaType = 'all') =>
    client.get<TitleCard[]>('/catalog/discover', { params: { lang, limit, mediaType }, validateStatus: (s) => s < 500 }),
}
