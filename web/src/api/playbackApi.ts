import client from './client'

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

export const playbackApi = {
  getManifest: (mediaFileId: number) =>
    client.get<{ url: string; mediaFileId: number }>(`/playback/media/${mediaFileId}/manifest.m3u8`),

  getStatus: (mediaFileId: number) =>
    client.get<{ hlsReady: boolean; transcoding: boolean; status: string }>(`/playback/media/${mediaFileId}/status`),

  prepare: (mediaFileId: number) =>
    client.post(`/playback/media/${mediaFileId}/prepare`),

  getTracks: (mediaFileId: number) =>
    client.get<TrackInfo[]>(`/playback/media/${mediaFileId}/tracks`),

  getProgress: (mediaFileId: number) =>
    client.get<{ positionSec: number; durationSec: number; completed: boolean }>(`/playback/media/${mediaFileId}/progress`),

  saveProgress: (mediaFileId: number, positionSec: number, durationSec: number) =>
    client.post('/playback/progress', { mediaFileId, positionSec, durationSec }),

  getAdjacent: (mediaFileId: number) =>
    client.get<AdjacentEpisodes>(`/playback/media/${mediaFileId}/adjacent`),

  getSubtitleVtt: (mediaFileId: number, trackId: number) =>
    client.get<string>(`/playback/media/${mediaFileId}/subtitles/${trackId}.vtt`, {
      responseType: 'text',
    }),
}
