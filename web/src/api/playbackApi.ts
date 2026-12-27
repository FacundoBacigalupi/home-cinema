import client from './client'
import { getProfileId } from './profile'

export interface TrackInfo {
  id: number
  type: 'VIDEO' | 'AUDIO' | 'SUBTITLE'
  source: 'EMBEDDED' | 'EXTERNAL'
  codec?: string
  languageCode?: string
  displayName?: string
  isDefault: boolean
  isForced: boolean
  isCommentary: boolean
  channels?: string
  streamIndex?: number
}

export interface AdjacentEpisodes {
  /** Title of what is playing, or the file name when it is not identified. */
  name?: string
  season?: number
  episode?: number
  episodeTitle?: string
  prev: number | null
  next: number | null
  titleId?: number
  prevSeason?: number
  prevEpisode?: number
  prevTitle?: string
  nextSeason?: number
  nextEpisode?: number
  nextTitle?: string
}

export interface OpenedStream {
  key: string
  url: string
  durationSec: number
  mode: 'copy' | 'transcode'
  quality: string
  qualities: string[]
}

export interface StreamStatus {
  availableSec: number
  complete: boolean
  errorCode: string | null
  errorAt: string | null
}

export interface OnlineSubtitle {
  fileId: number
  language: string
  release: string
  downloads: number
  hearingImpaired: boolean
  matchesFile: boolean
}

export interface ContinueItem {
  mediaFileId: number
  titleName: string
  posterPath?: string
  backdropPath?: string
  progressPercent: number
  season?: number
  episode?: number
}

export const playbackApi = {
  searchSubtitles: (mediaFileId: number, languages: string) =>
    client.get<OnlineSubtitle[]>(`/playback/media/${mediaFileId}/subtitles/search`, { params: { languages } }),

  downloadSubtitle: (mediaFileId: number, s: OnlineSubtitle) =>
    client.post<{ trackId: number }>(`/playback/media/${mediaFileId}/subtitles/download`,
      { fileId: s.fileId, language: s.language, release: s.release }),

  openStream: (mediaFileId: number, quality: string) =>
    client.post<OpenedStream>(`/playback/media/${mediaFileId}/stream`, null, { params: { quality } }),

  getStreamStatus: (key: string) =>
    client.get<StreamStatus>(`/playback/streams/${key}`),

  getTracks: (mediaFileId: number) =>
    client.get<TrackInfo[]>(`/playback/media/${mediaFileId}/tracks`),

  getProgress: (mediaFileId: number) =>
    client.get<{ positionSec: number; durationSec: number; completed: boolean }>(`/playback/media/${mediaFileId}/progress`),

  saveProgress: (mediaFileId: number, positionSec: number, durationSec: number) =>
    client.post('/playback/progress', { mediaFileId, positionSec, durationSec }),

  /** For a page that is closing: a normal request would be cancelled with it. */
  saveProgressOnExit: (mediaFileId: number, positionSec: number, durationSec: number) => {
    if (!window.fetch) return
    const profile = getProfileId()
    const headers: Record<string, string> = { 'Content-Type': 'application/json' }
    if (profile) headers['X-Profile-Id'] = profile
    window.fetch('/api/v1/playback/progress', {
      method: 'POST',
      keepalive: true,
      headers,
      body: JSON.stringify({ mediaFileId, positionSec, durationSec }),
    }).catch(() => {})
  },

  getContinueWatching: () =>
    client.get<ContinueItem[]>('/playback/continue-watching'),

  getAdjacent: (mediaFileId: number) =>
    client.get<AdjacentEpisodes>(`/playback/media/${mediaFileId}/adjacent`),

  getSubtitleVtt: (mediaFileId: number, trackId: number) =>
    client.get<string>(`/playback/media/${mediaFileId}/subtitles/${trackId}.vtt`, {
      responseType: 'text',
    }),
}
