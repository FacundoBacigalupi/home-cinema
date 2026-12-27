import { useCallback, useEffect, useRef, useState, type RefObject } from 'react'
import Hls from 'hls.js'
import { playbackApi, type OpenedStream } from '../../api/playbackApi'

const QUALITY_KEY = 'homecinema.quality'
/** Seconds that must be ready before playing when the server is still repackaging the file. */
const HEAD_START = 8
const NETWORK_RETRIES = 6

export interface StreamProblem {
  code: string
  /** Time in the video where it stops, when known. */
  at?: string
}

/** Through Tailscale the video travels encrypted and often over the internet, so it starts small. */
function defaultQuality() {
  const host = window.location.hostname
  // Tailscale uses 100.64.0.0/10 and names ending in .ts.net.
  const tailscale = /^100\.(6[4-9]|[7-9]\d|1[01]\d|12[0-7])\./.test(host) || /\.ts\.net$/i.test(host)
  return tailscale ? '480p' : 'auto'
}

function savedQuality() {
  try {
    return localStorage.getItem(QUALITY_KEY) || defaultQuality()
  } catch {
    return defaultQuality()
  }
}

function problemFrom(error: unknown): StreamProblem {
  const code = (error as { response?: { data?: { code?: string } } })?.response?.data?.code
  if (code) return { code }
  return { code: (error as { response?: unknown })?.response ? 'GENERIC' : 'NETWORK' }
}

const sleep = (ms: number) => new Promise(resolve => setTimeout(resolve, ms))

/** Opens the video stream, attaches it to the video element and keeps it going. */
export function useStream(mediaFileId: number, videoRef: RefObject<HTMLVideoElement>) {
  const hlsRef = useRef<Hls | null>(null)
  const streamRef = useRef<OpenedStream | null>(null)
  const availableRef = useRef(Infinity)
  const positionRef = useRef(0)
  const wantedRef = useRef<number | null>(null)

  const [quality, setQualityState] = useState(savedQuality)
  const [qualities, setQualities] = useState<string[]>([])
  const [duration, setDuration] = useState(0)
  const [loading, setLoading] = useState(true)
  const [preparing, setPreparing] = useState(false)
  const [problem, setProblem] = useState<StreamProblem | null>(null)
  const [warning, setWarning] = useState<StreamProblem | null>(null)
  const [attempt, setAttempt] = useState(0)

  // A new video starts from its own saved position, not from the previous one.
  useEffect(() => {
    positionRef.current = 0
  }, [mediaFileId])

  useEffect(() => {
    const video = videoRef.current
    if (!video) return
    let cancelled = false
    let statusTimer: ReturnType<typeof setInterval> | null = null
    let networkRetries = 0
    let mediaRetries = 0

    setLoading(true)
    setPreparing(false)
    setProblem(null)
    setWarning(null)
    availableRef.current = Infinity

    const trackPosition = () => {
      if (video.currentTime > 0) positionRef.current = video.currentTime
    }
    video.addEventListener('timeupdate', trackPosition)

    const checkStatus = async (key: string) => {
      const { data } = await playbackApi.getStreamStatus(key)
      availableRef.current = data.complete ? Infinity : data.availableSec
      if (data.errorCode && !cancelled) setWarning({ code: data.errorCode, at: data.errorAt ?? undefined })
      return data
    }

    const start = async () => {
      const opened = (await playbackApi.openStream(mediaFileId, quality)).data
      if (cancelled) return
      streamRef.current = opened
      setDuration(opened.durationSec)
      setQualities(opened.qualities)

      let from = positionRef.current
      if (from === 0) {
        const progress = (await playbackApi.getProgress(mediaFileId)).data
        if (!progress.completed && progress.positionSec > 10) from = progress.positionSec
        positionRef.current = from
      }

      if (opened.mode === 'copy') {
        let status = await checkStatus(opened.key)
        while (!cancelled && !status.complete && !status.errorCode
          && status.availableSec < Math.min(from + HEAD_START, opened.durationSec)) {
          setPreparing(true)
          await sleep(1000)
          status = await checkStatus(opened.key)
        }
        if (cancelled) return
        if (status.errorCode && status.availableSec <= from) {
          setProblem({ code: status.errorCode, at: status.errorAt ?? undefined })
          setLoading(false)
          return
        }
        setPreparing(false)
      }
      statusTimer = setInterval(() => {
        checkStatus(opened.key).catch(() => {})
      }, 4000)

      const onReady = () => {
        setLoading(false)
        video.play().catch(() => {})
      }

      if (!Hls.isSupported()) {
        if (!video.canPlayType('application/vnd.apple.mpegurl')) {
          setProblem({ code: 'UNSUPPORTED' })
          return
        }
        video.src = opened.url
        video.addEventListener('loadedmetadata', () => { video.currentTime = from; onReady() }, { once: true })
        return
      }

      // The server holds a segment request until FFmpeg has produced it, so allow for a long wait.
      const policy = {
        default: {
          maxTimeToFirstByteMs: 45000,
          maxLoadTimeMs: 90000,
          timeoutRetry: { maxNumRetry: 3, retryDelayMs: 500, maxRetryDelayMs: 4000 },
          errorRetry: { maxNumRetry: 6, retryDelayMs: 1000, maxRetryDelayMs: 8000 },
        },
      }
      const hls = new Hls({
        startPosition: from,
        maxBufferLength: 60,
        maxMaxBufferLength: 120,
        backBufferLength: 30,
        maxBufferHole: 1,
        fragLoadPolicy: policy,
        playlistLoadPolicy: policy,
        manifestLoadPolicy: policy,
      })
      hlsRef.current = hls
      hls.on(Hls.Events.MANIFEST_PARSED, onReady)
      hls.on(Hls.Events.FRAG_BUFFERED, () => {
        networkRetries = 0
      })
      hls.on(Hls.Events.ERROR, async (_, data) => {
        if (!data.fatal) return
        if (data.type === Hls.ErrorTypes.MEDIA_ERROR && mediaRetries < 3) {
          mediaRetries++
          hls.recoverMediaError()
          // Still failing on the same spot: jump over the damaged piece.
          if (mediaRetries === 3) video.currentTime = positionRef.current + 4
          return
        }
        const status = await checkStatus(opened.key).catch(() => null)
        if (cancelled) return
        if (data.type === Hls.ErrorTypes.NETWORK_ERROR && !status?.errorCode && networkRetries < NETWORK_RETRIES) {
          networkRetries++
          await sleep(Math.min(1000 * networkRetries, 5000))
          if (!cancelled) hls.startLoad()
          return
        }
        setLoading(false)
        setProblem(status?.errorCode
          ? { code: status.errorCode, at: status.errorAt ?? undefined }
          : { code: data.type === Hls.ErrorTypes.NETWORK_ERROR ? 'NETWORK' : 'GENERIC' })
      })
      hls.loadSource(opened.url)
      hls.attachMedia(video)
    }

    start().catch(error => {
      if (cancelled) return
      setLoading(false)
      setProblem(problemFrom(error))
    })

    return () => {
      cancelled = true
      wantedRef.current = null
      if (statusTimer) clearInterval(statusTimer)
      video.removeEventListener('timeupdate', trackPosition)
      hlsRef.current?.destroy()
      hlsRef.current = null
      video.removeAttribute('src')
      video.load()
    }
  }, [mediaFileId, quality, attempt, videoRef])

  /** Jumps to a time. If that part is not ready yet, waits for it instead of stopping at the edge. */
  const seekTo = useCallback((time: number) => {
    const video = videoRef.current
    const stream = streamRef.current
    if (!video || !stream) return
    const target = Math.max(0, Math.min(time, stream.durationSec - 1))
    if (stream.mode !== 'copy' || target < availableRef.current - 2) {
      wantedRef.current = null
      setPreparing(false)
      video.currentTime = target
      return
    }
    wantedRef.current = target
    setPreparing(true)
    const wait = async () => {
      while (wantedRef.current === target) {
        const { data } = await playbackApi.getStreamStatus(stream.key)
        availableRef.current = data.complete ? Infinity : data.availableSec
        if (data.complete || data.availableSec > target + 4) {
          video.currentTime = target
          break
        }
        if (data.errorCode) {
          setWarning({ code: data.errorCode, at: data.errorAt ?? undefined })
          break
        }
        await sleep(1000)
      }
      if (wantedRef.current === target) {
        wantedRef.current = null
        setPreparing(false)
      }
    }
    wait().catch(() => setPreparing(false))
  }, [videoRef])

  const setQuality = useCallback((value: string) => {
    try {
      localStorage.setItem(QUALITY_KEY, value)
    } catch {
      // Not remembered for next time.
    }
    setQualityState(value)
  }, [])

  const retry = useCallback(() => setAttempt(value => value + 1), [])

  return { hlsRef, positionRef, duration, loading, preparing, problem, warning, quality, qualities, setQuality, seekTo, retry }
}
