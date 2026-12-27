import React, { useEffect, useRef, useState, useCallback } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { playbackApi, type TrackInfo, type AdjacentEpisodes } from '../../api/playbackApi'
import { useStream } from './useStream'
import SubtitleSearch from './SubtitleSearch'

const PROGRESS_INTERVAL = 15000

/** Spanish first, then English, then everything else in the file's order. */
function languageRank(track: TrackInfo) {
  const code = (track.languageCode || '').toLowerCase()
  if (/^(es|spa)\b/.test(code)) return 0
  if (/^(en|eng)\b/.test(code)) return 1
  return 2
}

interface VttCue {
  start: number
  end: number
  text: string
}

function parseVtt(vttText: string): VttCue[] {
  const cues: VttCue[] = []
  const blocks = vttText.replace(/\r\n/g, '\n').split(/\n\n+/)
  for (const block of blocks) {
    const lines = block.trim().split('\n')
    const timingIdx = lines.findIndex(l => l.includes('-->'))
    if (timingIdx < 0) continue
    const [startStr, restStr] = lines[timingIdx].split(' --> ')
    const endStr = restStr.trim().split(/\s/)[0]
    const parseTime = (s: string): number => {
      const parts = s.trim().replace(',', '.').split(':')
      if (parts.length === 3) return +parts[0] * 3600 + +parts[1] * 60 + parseFloat(parts[2])
      return +parts[0] * 60 + parseFloat(parts[1])
    }
    const text = lines.slice(timingIdx + 1).join('\n').trim().replace(/<[^>]+>/g, '')
    if (text) cues.push({ start: parseTime(startStr), end: parseTime(endStr), text })
  }
  return cues
}

export default function PlayerPage() {
  const { mediaFileId } = useParams<{ mediaFileId: string }>()
  const { t } = useTranslation()
  const navigate = useNavigate()
  const videoRef = useRef<HTMLVideoElement>(null)
  const progressTimerRef = useRef<ReturnType<typeof setInterval> | null>(null)
  const containerRef = useRef<HTMLDivElement>(null)
  const hideControlsTimer = useRef<ReturnType<typeof setTimeout> | null>(null)

  const { hlsRef, positionRef, duration, loading, preparing, problem, warning, quality, qualities,
    setQuality, seekTo, retry } = useStream(parseInt(mediaFileId ?? '0'), videoRef)

  const [tracks, setTracks] = useState<TrackInfo[]>([])
  const [showControls, setShowControls] = useState(true)
  const [isPlaying, setIsPlaying] = useState(false)
  const [currentTime, setCurrentTime] = useState(0)
  const [volume, setVolume] = useState(1)
  const [isFullscreen, setIsFullscreen] = useState(false)
  const [showSubMenu, setShowSubMenu] = useState<'audio' | 'subtitle' | 'quality' | null>(null)
  const [activeSubtitle, setActiveSubtitle] = useState<number | null>(null)
  const [subtitleCues, setSubtitleCues] = useState<VttCue[]>([])
  const [searchingSubtitles, setSearchingSubtitles] = useState(false)
  const [adjacent, setAdjacent] = useState<AdjacentEpisodes | null>(null)
  const [autoNextCountdown, setAutoNextCountdown] = useState<number | null>(null)
  const autoNextTimer = useRef<ReturnType<typeof setTimeout> | null>(null)
  const playButtonRef = useRef<HTMLButtonElement>(null)
  const seekBarRef = useRef<HTMLInputElement>(null)
  const backButtonRef = useRef<HTMLButtonElement>(null)
  // A remote has few keys: OK moves into the control bar, where the arrows walk the buttons.
  const browsingControls = useRef(false)
  // The open audio, subtitle or quality menu, and the button that opened it.
  const menuRef = useRef<HTMLDivElement>(null)
  const menuOpener = useRef<HTMLElement | null>(null)

  const resetHideTimer = useCallback(() => {
    setShowControls(true)
    if (hideControlsTimer.current) clearTimeout(hideControlsTimer.current)
    // The controls stay while a menu is open.
    const hide = () => {
      if (menuRef.current) { hideControlsTimer.current = setTimeout(hide, 3000); return }
      setShowControls(false)
      // Nothing stays focused out of sight.
      if (browsingControls.current) {
        browsingControls.current = false
        ;(document.activeElement as HTMLElement | null)?.blur()
      }
    }
    // Longer with a remote, which takes a while to get across the bar.
    hideControlsTimer.current = setTimeout(hide, browsingControls.current ? 6000 : 3000)
  }, [])

  // With a remote, an opened menu takes the focus and gives it back when it closes.
  useEffect(() => {
    if (!browsingControls.current) return
    const menu = menuRef.current
    if (menu) {
      menuOpener.current = document.activeElement as HTMLElement | null
      const item = menu.querySelector<HTMLElement>('[aria-current="true"]') || menu.querySelector<HTMLElement>('button')
      item?.focus()
    } else {
      // Not when the online search took over: it focuses itself.
      if (!containerRef.current?.querySelector('[role="dialog"]')) menuOpener.current?.focus()
      menuOpener.current = null
    }
  }, [showSubMenu])

  // Uses the remembered position: the video element reads 0 while a stream is being reloaded.
  const saveProgress = useCallback(() => {
    if (!mediaFileId || !duration) return
    const pos = Math.floor(positionRef.current)
    if (pos > 0) playbackApi.saveProgress(parseInt(mediaFileId), pos, Math.floor(duration)).catch(() => {})
  }, [mediaFileId, duration, positionRef])

  useEffect(() => {
    const timer = setInterval(saveProgress, PROGRESS_INTERVAL)
    return () => {
      clearInterval(timer)
      saveProgress()
    }
  }, [saveProgress])

  // Closing the tab or leaving the app does not run the cleanup above.
  useEffect(() => {
    const save = () => {
      const pos = Math.floor(positionRef.current)
      if (mediaFileId && duration && pos > 0) {
        playbackApi.saveProgressOnExit(parseInt(mediaFileId), pos, Math.floor(duration))
      }
    }
    const onHidden = () => { if (document.visibilityState === 'hidden') save() }
    window.addEventListener('pagehide', save)
    document.addEventListener('visibilitychange', onHidden)
    return () => {
      window.removeEventListener('pagehide', save)
      document.removeEventListener('visibilitychange', onHidden)
    }
  }, [mediaFileId, duration, positionRef])

  // Reset what belongs to the previous video
  useEffect(() => {
    if (!mediaFileId) return
    setCurrentTime(0)
    setTracks([])
    setActiveSubtitle(null)
    setSubtitleCues([])
    setSearchingSubtitles(false)
    setAutoNextCountdown(null)
    playbackApi.getTracks(parseInt(mediaFileId)).then(res => setTracks(res.data)).catch(() => {})
  }, [mediaFileId])

  // Fetch adjacent episodes
  useEffect(() => {
    if (!mediaFileId) return
    setAdjacent(null)
    playbackApi.getAdjacent(parseInt(mediaFileId))
      .then(res => setAdjacent(res.data))
      .catch(() => {})
  }, [mediaFileId])

  // Video event listeners
  useEffect(() => {
    const video = videoRef.current
    if (!video) return
    const onPlay = () => setIsPlaying(true)
    const onPause = () => setIsPlaying(false)
    const onTimeUpdate = () => setCurrentTime(video.currentTime)
    const onVolumeChange = () => setVolume(video.volume)
    const onEnded = () => {
      if (adjacent?.next) {
        let count = 5
        setAutoNextCountdown(count)
        autoNextTimer.current = setInterval(() => {
          count--
          if (count <= 0) {
            clearInterval(autoNextTimer.current!)
            autoNextTimer.current = null
            setAutoNextCountdown(null)
            // Replace, so that Back leaves the player instead of returning to the previous episode.
            navigate(`/watch/${adjacent.next}`, { replace: true, state: { titleId: adjacent.titleId } })
          } else {
            setAutoNextCountdown(count)
          }
        }, 1000)
      }
    }
    video.addEventListener('play', onPlay)
    video.addEventListener('pause', onPause)
    video.addEventListener('timeupdate', onTimeUpdate)
    video.addEventListener('volumechange', onVolumeChange)
    video.addEventListener('ended', onEnded)
    return () => {
      video.removeEventListener('play', onPlay)
      video.removeEventListener('pause', onPause)
      video.removeEventListener('timeupdate', onTimeUpdate)
      video.removeEventListener('volumechange', onVolumeChange)
      video.removeEventListener('ended', onEnded)
      if (autoNextTimer.current) {
        clearInterval(autoNextTimer.current)
        autoNextTimer.current = null
      }
    }
  }, [adjacent, navigate])

  // Keyboard and remote. What the arrows do follows what is on screen:
  // controls hidden, left and right seek; controls shown, they move between buttons.
  useEffect(() => {
    const handleKey = (e: KeyboardEvent) => {
      const video = videoRef.current
      const player = containerRef.current
      if (!video || !player) return
      const target = e.target as HTMLInputElement
      // Text boxes keep their keys; the sliders are handled here.
      if (target.tagName === 'INPUT' && target.type !== 'range') return

      const arrow = ['ArrowLeft', 'ArrowRight', 'ArrowUp', 'ArrowDown'].indexOf(e.key) >= 0
      const sideways = e.key === 'ArrowLeft' ? -1 : e.key === 'ArrowRight' ? 1 : 0
      const vertical = e.key === 'ArrowUp' ? -1 : e.key === 'ArrowDown' ? 1 : 0
      const byRemote = () => {
        browsingControls.current = true
        document.documentElement.classList.add('remote')
        resetHideTimer()
      }

      const menu = menuRef.current
      if (browsingControls.current && menu) {
        // Up and down walk the menu; sideways or back closes it. OK presses the item on its own.
        if (vertical) {
          e.preventDefault()
          const items = Array.from(menu.querySelectorAll<HTMLButtonElement>('button'))
          const index = items.indexOf(document.activeElement as HTMLButtonElement)
          items[Math.max(0, Math.min(items.length - 1, index + vertical))]?.focus()
        } else if (sideways || e.key === 'Escape' || e.key === 'Backspace') {
          e.preventDefault()
          setShowSubMenu(null)
        }
        resetHideTimer()
        return
      }

      // The bar at the bottom, plus the next-episode buttons while they are offered.
      const row = Array.from(player.querySelectorAll<HTMLButtonElement>('[data-row] button'))
      const seekBar = seekBarRef.current
      const back = backButtonRef.current
      const active = document.activeElement as HTMLElement | null

      if (browsingControls.current) {
        if (e.key === 'Escape' || e.key === 'Backspace') {
          e.preventDefault()
          browsingControls.current = false
          setShowSubMenu(null)
          active?.blur()
          return
        }
        if (arrow) {
          e.preventDefault()
          byRemote()
          if (active === seekBar) {
            if (sideways) seekTo(video.currentTime + 10 * sideways)
            else if (vertical > 0) playButtonRef.current?.focus()
            else back?.focus()
          } else if (active === back) {
            if (vertical > 0) seekBar?.focus()
          } else {
            const index = row.indexOf(active as HTMLButtonElement)
            if (index < 0) playButtonRef.current?.focus()
            else if (sideways) row[(index + sideways + row.length) % row.length].focus()
            else if (vertical < 0) seekBar?.focus()
          }
          return
        }
        // OK and space press the focused button on their own.
        if ((e.key === 'Enter' || e.key === ' ') && active?.tagName === 'BUTTON') { resetHideTimer(); return }
      } else if (arrow || (e.key === 'Enter' && target.tagName !== 'BUTTON')) {
        e.preventDefault()
        const seeking = !showControls && sideways !== 0
        byRemote()
        if (seeking) {
          seekTo(video.currentTime + 10 * sideways)
          seekBar?.focus()
        } else {
          playButtonRef.current?.focus()
        }
        return
      }

      switch (e.key) {
        case ' ':
        case 'MediaPlayPause':
          e.preventDefault()
          isPlaying ? video.pause() : video.play()
          resetHideTimer()
          break
        case 'f':
        case 'F':
          toggleFullscreen()
          break
        case 'Escape':
          if (!document.fullscreenElement) navigate(-1)
          break
      }
    }
    window.addEventListener('keydown', handleKey)
    return () => window.removeEventListener('keydown', handleKey)
  }, [isPlaying, showControls, navigate, resetHideTimer, seekTo])

  // Fullscreen change listener
  useEffect(() => {
    const onFsChange = () => setIsFullscreen(!!document.fullscreenElement)
    document.addEventListener('fullscreenchange', onFsChange)
    return () => document.removeEventListener('fullscreenchange', onFsChange)
  }, [])

  const togglePlay = useCallback(() => {
    const video = videoRef.current
    if (!video || loading) return
    isPlaying ? video.pause() : video.play()
    resetHideTimer()
  }, [isPlaying, loading, resetHideTimer])

  const handleSeek = (e: React.ChangeEvent<HTMLInputElement>) => {
    seekTo(parseFloat(e.target.value))
  }

  const handleVolumeChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const video = videoRef.current
    if (!video) return
    video.volume = parseFloat(e.target.value)
  }

  const seek = (delta: number) => {
    const video = videoRef.current
    if (!video) return
    seekTo(video.currentTime + delta)
    resetHideTimer()
  }

  const toggleFullscreen = async () => {
    if (!containerRef.current) return
    if (!document.fullscreenElement) {
      await containerRef.current.requestFullscreen()
    } else {
      await document.exitFullscreen()
    }
  }

  const setSubtitleTrack = useCallback(async (trackId: number | null) => {
    if (!mediaFileId) return
    setSubtitleCues([])
    setActiveSubtitle(null)
    setShowSubMenu(null)
    if (trackId === null) return
    try {
      const res = await playbackApi.getSubtitleVtt(parseInt(mediaFileId), trackId)
      const cues = parseVtt(res.data)
      setSubtitleCues(cues)
      setActiveSubtitle(trackId)
    } catch {
      // subtitle fetch failed silently
    }
  }, [mediaFileId])

  const formatTime = (s: number) => {
    if (!isFinite(s) || s < 0) return '0:00'
    const h = Math.floor(s / 3600)
    const m = Math.floor((s % 3600) / 60)
    const sec = Math.floor(s % 60)
    if (h > 0) return `${h}:${m.toString().padStart(2, '0')}:${sec.toString().padStart(2, '0')}`
    return `${m}:${sec.toString().padStart(2, '0')}`
  }

  const VolumeIcon = () => {
    if (volume === 0) return (
      <svg className="w-5 h-5" fill="currentColor" viewBox="0 0 24 24">
        <path d="M16.5 12c0-1.77-1.02-3.29-2.5-4.03v2.21l2.45 2.45c.03-.2.05-.41.05-.63zm2.5 0c0 .94-.2 1.82-.54 2.64l1.51 1.51C20.63 14.91 21 13.5 21 12c0-4.28-2.99-7.86-7-8.77v2.06c2.89.86 5 3.54 5 6.71zM4.27 3L3 4.27 7.73 9H3v6h4l5 5v-6.73l4.25 4.25c-.67.52-1.42.93-2.25 1.18v2.06c1.38-.31 2.63-.95 3.69-1.81L19.73 21 21 19.73l-9-9L4.27 3zM12 4L9.91 6.09 12 8.18V4z"/>
      </svg>
    )
    if (volume < 0.5) return (
      <svg className="w-5 h-5" fill="currentColor" viewBox="0 0 24 24">
        <path d="M18.5 12c0-1.77-1.02-3.29-2.5-4.03v8.05c1.48-.73 2.5-2.25 2.5-4.02zM5 9v6h4l5 5V4L9 9H5z"/>
      </svg>
    )
    return (
      <svg className="w-5 h-5" fill="currentColor" viewBox="0 0 24 24">
        <path d="M3 9v6h4l5 5V4L7 9H3zm13.5 3c0-1.77-1.02-3.29-2.5-4.03v8.05c1.48-.73 2.5-2.25 2.5-4.02zM14 3.23v2.06c2.89.86 5 3.54 5 6.71s-2.11 5.85-5 6.71v2.06c4.01-.91 7-4.49 7-8.77s-2.99-7.86-7-8.77z"/>
      </svg>
    )
  }

  const subtitleTracks = tracks.filter(t => t.type === 'SUBTITLE').sort((a, b) => languageRank(a) - languageRank(b))
  const audioTracks = tracks.filter(t => t.type === 'AUDIO')
  const activeCue = subtitleCues.find(c => currentTime >= c.start && currentTime <= c.end) ?? null

  const goBack = () => {
    saveProgress()
    // Back to where the video was opened from, when there is such a page.
    if (window.history.state && window.history.state.idx > 0) navigate(-1)
    else navigate('/library')
  }

  const navToEpisode = (epId: number) => {
    navigate(`/watch/${epId}`, { replace: true })
  }

  const handleOverlayClick = (e: React.MouseEvent) => {
    if (e.target === e.currentTarget) togglePlay()
  }

  return (
    <div
      ref={containerRef}
      className="player relative w-full h-screen bg-black overflow-hidden select-none"
      onMouseMove={resetHideTimer}
      onMouseDown={() => { browsingControls.current = false }}
    >
      <video
        ref={videoRef}
        className="w-full h-full object-contain"
        playsInline
      />

      {/* Loading spinner */}
      {(loading || preparing) && !problem && (
        <div className="absolute inset-0 flex flex-col items-center justify-center z-20 gap-4 pointer-events-none">
          <div className="w-12 h-12 border-4 border-white border-t-transparent rounded-full animate-spin" />
          {preparing && <p className="text-white text-sm opacity-75">{t('player.preparing')}</p>}
        </div>
      )}

      {/* Error */}
      {problem && (
        <div className="absolute inset-0 flex flex-col items-center justify-center z-30 text-white bg-black/90 px-6 text-center">
          <p className="text-lg mb-6 max-w-xl" role="alert">
            {t(`player.errors.${problem.code}`, { at: problem.at, defaultValue: t('player.error') })}
          </p>
          <div className="flex gap-3">
            <button autoFocus onClick={retry} className="bg-cinema-accent text-white px-4 py-2 rounded-lg font-semibold">
              {t('action.retry')}
            </button>
            <button onClick={() => navigate(-1)} className="bg-white text-black px-4 py-2 rounded-lg font-semibold">
              {t('action.back')}
            </button>
          </div>
        </div>
      )}

      {warning && !problem && (
        <div className="absolute top-4 left-16 right-4 z-20 flex justify-center pointer-events-none">
          <p className="bg-yellow-900/90 text-yellow-100 text-sm px-4 py-2 rounded-lg" role="status">
            {t(`player.errors.${warning.code}`, { at: warning.at, defaultValue: t('player.error') })}
          </p>
        </div>
      )}

      {/* Auto-next countdown */}
      {autoNextCountdown !== null && adjacent?.next && (
        <div data-row className="absolute bottom-28 right-6 z-30 bg-black/80 rounded-xl px-5 py-4 flex flex-col items-end gap-2">
          <p className="text-white text-sm">
            {adjacent.nextTitle
              ? `S${adjacent.nextSeason}E${adjacent.nextEpisode} — ${adjacent.nextTitle}`
              : `S${adjacent.nextSeason}E${adjacent.nextEpisode}`}
          </p>
          <div className="flex items-center gap-3">
            <button
              onClick={() => { clearInterval(autoNextTimer.current!); setAutoNextCountdown(null) }}
              className="text-cinema-muted text-xs hover:text-white transition"
            >
              {t('action.cancel')}
            </button>
            <button
              onClick={() => { clearInterval(autoNextTimer.current!); autoNextTimer.current = null; setAutoNextCountdown(null); navToEpisode(adjacent.next!) }}
              className="bg-cinema-accent text-white text-sm font-semibold px-4 py-1.5 rounded-lg hover:bg-cinema-accent-hover transition"
            >
              {t('action.continue')} ({autoNextCountdown}s)
            </button>
          </div>
        </div>
      )}

      {searchingSubtitles && mediaFileId && (
        <SubtitleSearch
          mediaFileId={parseInt(mediaFileId)}
          onClose={() => setSearchingSubtitles(false)}
          onDownloaded={async trackId => {
            setSearchingSubtitles(false)
            const res = await playbackApi.getTracks(parseInt(mediaFileId))
            setTracks(res.data)
            setSubtitleTrack(trackId)
          }}
        />
      )}

      {/* Custom subtitle overlay */}
      {activeCue && (
        <div className="absolute bottom-24 left-0 right-0 flex justify-center pointer-events-none z-20 px-4">
          <div className="bg-black/80 text-white text-lg px-5 py-2 rounded-lg text-center max-w-[80%] leading-snug">
            {activeCue.text.split('\n').map((line, i, arr) => (
              <React.Fragment key={i}>{line}{i < arr.length - 1 && <br />}</React.Fragment>
            ))}
          </div>
        </div>
      )}

      {/* Controls overlay — click on empty area to toggle play */}
      <div
        className={`absolute inset-0 bg-gradient-to-t from-black/80 via-transparent to-black/40 transition-opacity duration-300 z-10 ${showControls ? 'opacity-100' : 'opacity-0 pointer-events-none'}`}
        onClick={handleOverlayClick}
      >
        {/* Back button */}
        <button
          ref={backButtonRef}
          onClick={(e) => { e.stopPropagation(); goBack() }}
          className="absolute top-4 left-4 bg-black/50 text-white p-2 rounded-full hover:bg-black/70 transition"
        >
          <svg className="w-6 h-6" fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
            <path strokeLinecap="round" strokeLinejoin="round" d="M15 19l-7-7 7-7" />
          </svg>
        </button>

        {/* What is playing */}
        {adjacent?.name && (
          <div className="absolute top-4 left-20 right-4 pointer-events-none">
            <p className="text-white text-lg font-semibold truncate">{adjacent.name}</p>
            {adjacent.season !== undefined && (
              <p className="text-cinema-muted text-sm truncate">
                S{adjacent.season}E{adjacent.episode}{adjacent.episodeTitle ? ` · ${adjacent.episodeTitle}` : ''}
              </p>
            )}
          </div>
        )}

        {/* Center play/pause indicator (big) */}
        <div className="absolute inset-0 flex items-center justify-center pointer-events-none">
          <div className="opacity-0 group-hover:opacity-100" />
        </div>

        {/* Bottom controls */}
        <div className="absolute bottom-0 left-0 right-0 px-4 pb-4" onClick={e => e.stopPropagation()}>
          {/* Seek bar */}
          <input
            ref={seekBarRef}
            type="range"
            min={0}
            max={duration || 1}
            value={currentTime}
            onChange={handleSeek}
            disabled={loading || !duration}
            className="w-full h-1 mb-3 accent-cinema-accent cursor-pointer disabled:opacity-40 disabled:cursor-not-allowed"
          />

          <div data-row className="flex items-center justify-between gap-2">
            {/* Left side controls */}
            <div className="flex items-center gap-2">
              {/* Prev episode */}
              {adjacent?.prev && (
                <button
                  onClick={() => navToEpisode(adjacent.prev!)}
                  title="Episodio anterior"
                  className="text-white hover:text-cinema-accent transition p-1"
                >
                  <svg className="w-5 h-5" fill="currentColor" viewBox="0 0 24 24">
                    <path d="M6 6h2v12H6zm3.5 6l8.5 6V6z"/>
                  </svg>
                </button>
              )}

              {/* Seek back 10s */}
              <button onClick={() => seek(-10)} className="text-white hover:text-cinema-accent transition p-1">
                <svg className="w-6 h-6" fill="currentColor" viewBox="0 0 24 24">
                  <path d="M12 5V1L7 6l5 5V7c3.31 0 6 2.69 6 6s-2.69 6-6 6-6-2.69-6-6H4c0 4.42 3.58 8 8 8s8-3.58 8-8-3.58-8-8-8z"/>
                  <text x="9" y="15.5" fontSize="5" fill="currentColor" textAnchor="middle" fontFamily="sans-serif">10</text>
                </svg>
              </button>

              {/* Play/Pause */}
              <button ref={playButtonRef} onClick={togglePlay}
                className="text-white hover:text-cinema-accent transition rounded focus:outline-none focus:ring-2 focus:ring-cinema-accent">
                {isPlaying ? (
                  <svg className="w-8 h-8" fill="currentColor" viewBox="0 0 24 24"><path d="M6 19h4V5H6v14zm8-14v14h4V5h-4z"/></svg>
                ) : (
                  <svg className="w-8 h-8" fill="currentColor" viewBox="0 0 24 24"><path d="M8 5v14l11-7z"/></svg>
                )}
              </button>

              {/* Seek forward 10s */}
              <button onClick={() => seek(10)} className="text-white hover:text-cinema-accent transition p-1">
                <svg className="w-6 h-6" fill="currentColor" viewBox="0 0 24 24">
                  <path d="M12 5V1l5 5-5 5V7c-3.31 0-6 2.69-6 6s2.69 6 6 6 6-2.69 6-6h2c0 4.42-3.58 8-8 8s-8-3.58-8-8 3.58-8 8-8z"/>
                  <text x="15" y="15.5" fontSize="5" fill="currentColor" textAnchor="middle" fontFamily="sans-serif">10</text>
                </svg>
              </button>

              {/* Next episode */}
              {adjacent?.next && (
                <button
                  onClick={() => navToEpisode(adjacent.next!)}
                  title="Siguiente episodio"
                  className="text-white hover:text-cinema-accent transition p-1"
                >
                  <svg className="w-5 h-5" fill="currentColor" viewBox="0 0 24 24">
                    <path d="M6 18l8.5-6L6 6v12zm2-8.14L11.03 12 8 14.14V9.86zM16 6h2v12h-2z"/>
                  </svg>
                </button>
              )}

              {/* Time */}
              <span className="text-white text-sm font-mono whitespace-nowrap ml-1">
                {formatTime(currentTime)} / {formatTime(duration)}
              </span>
            </div>

            {/* Right side controls */}
            <div className="flex items-center gap-2">
              {/* Volume */}
              <div className="flex items-center gap-1.5 group/vol">
                <button
                  onClick={() => {
                    const video = videoRef.current
                    if (video) video.volume = video.volume > 0 ? 0 : 1
                  }}
                  className="text-white hover:text-cinema-accent transition"
                >
                  <VolumeIcon />
                </button>
                <input
                  type="range"
                  min={0}
                  max={1}
                  step={0.05}
                  value={volume}
                  onChange={handleVolumeChange}
                  className="w-0 group-hover/vol:w-20 overflow-hidden transition-all duration-200 accent-cinema-accent cursor-pointer h-1"
                />
              </div>

              {/* Quality */}
              {qualities.length > 0 && (
                <div className="relative">
                  <button
                    onClick={() => setShowSubMenu(showSubMenu === 'quality' ? null : 'quality')}
                    className="text-white text-xs bg-black/50 px-3 py-1 rounded hover:bg-black/70 transition"
                  >
                    {quality === 'auto' ? t('player.qualityAuto') : quality}
                  </button>
                  {showSubMenu === 'quality' && (
                    <div ref={menuRef} className="absolute bottom-9 right-0 bg-cinema-surface rounded-lg shadow-xl p-2 min-w-44 max-h-[45vh] overflow-y-auto z-20">
                      {qualities.map(q => (
                        <button
                          key={q}
                          aria-current={q === quality}
                          onClick={() => { setQuality(q); setShowSubMenu(null) }}
                          className={`block w-full text-left text-xs px-3 py-2 hover:bg-cinema-hover rounded ${q === quality ? 'text-cinema-accent font-semibold' : 'text-white'}`}
                        >
                          {q === 'auto' ? t('player.qualityAuto') : q}
                        </button>
                      ))}
                    </div>
                  )}
                </div>
              )}

              {/* Audio tracks */}
              {audioTracks.length > 1 && (
                <div className="relative">
                  <button
                    onClick={() => setShowSubMenu(showSubMenu === 'audio' ? null : 'audio')}
                    className="text-white text-xs bg-black/50 px-3 py-1 rounded hover:bg-black/70 transition"
                  >
                    {t('player.audioTracks')}
                  </button>
                  {showSubMenu === 'audio' && (
                    <div ref={menuRef} className="absolute bottom-9 right-0 bg-cinema-surface rounded-lg shadow-xl p-2 min-w-44 max-h-[45vh] overflow-y-auto z-20">
                      {audioTracks.map((tr, i) => (
                        <button
                          key={tr.id}
                          onClick={() => {
                            if (hlsRef.current) hlsRef.current.audioTrack = i
                            setShowSubMenu(null)
                          }}
                          className="block w-full text-left text-white text-xs px-3 py-2 hover:bg-cinema-hover rounded"
                        >
                          {tr.displayName || tr.languageCode || 'Audio'}
                        </button>
                      ))}
                    </div>
                  )}
                </div>
              )}

              {/* Subtitles */}
              <div className="relative">
                  <button
                    onClick={() => setShowSubMenu(showSubMenu === 'subtitle' ? null : 'subtitle')}
                    className={`text-xs px-3 py-1 rounded transition ${activeSubtitle ? 'bg-cinema-accent text-white' : 'text-white bg-black/50 hover:bg-black/70'}`}
                  >
                    {t('player.subtitles')}
                  </button>
                  {showSubMenu === 'subtitle' && (
                    <div ref={menuRef} className="absolute bottom-9 right-0 bg-cinema-surface rounded-lg shadow-xl p-2 min-w-44 max-h-[45vh] overflow-y-auto z-20">
                      <button
                        onClick={() => setSubtitleTrack(null)}
                        className={`block w-full text-left text-xs px-3 py-2 hover:bg-cinema-hover rounded ${activeSubtitle === null ? 'text-cinema-accent font-semibold' : 'text-cinema-muted'}`}
                      >
                        {t('player.noSubtitles')}
                      </button>
                      {subtitleTracks.map(tr => (
                        <button
                          key={tr.id}
                          onClick={() => setSubtitleTrack(tr.id)}
                          aria-current={activeSubtitle === tr.id}
                          className={`block w-full text-left text-xs px-3 py-2 hover:bg-cinema-hover rounded ${activeSubtitle === tr.id ? 'text-cinema-accent font-semibold' : 'text-white'}`}
                        >
                          {tr.displayName || tr.languageCode || 'Subtitle'}
                        </button>
                      ))}
                      <button
                        onClick={() => { setShowSubMenu(null); setSearchingSubtitles(true) }}
                        className="block w-full text-left text-xs px-3 py-2 hover:bg-cinema-hover rounded text-white border-t border-cinema-border"
                      >
                        {t('player.searchSubtitles')}
                      </button>
                    </div>
                  )}
              </div>

              {/* Fullscreen */}
              <button onClick={toggleFullscreen} className="text-white hover:text-cinema-accent transition">
                {isFullscreen ? (
                  <svg className="w-6 h-6" fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
                    <path strokeLinecap="round" strokeLinejoin="round" d="M9 9V4.5M9 9H4.5M9 9L3.75 3.75M15 9h4.5M15 9V4.5M15 9l5.25-5.25M9 15H4.5M9 15v4.5M9 15l-5.25 5.25M15 15h4.5M15 15v4.5m0-4.5l5.25 5.25" />
                  </svg>
                ) : (
                  <svg className="w-6 h-6" fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
                    <path strokeLinecap="round" strokeLinejoin="round" d="M3.75 3.75v4.5m0-4.5h4.5m-4.5 0L9 9M3.75 20.25v-4.5m0 4.5h4.5m-4.5 0L9 15M20.25 3.75h-4.5m4.5 0v4.5m0-4.5L15 9m5.25 11.25h-4.5m4.5 0v-4.5m0 4.5L15 15" />
                  </svg>
                )}
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  )
}
