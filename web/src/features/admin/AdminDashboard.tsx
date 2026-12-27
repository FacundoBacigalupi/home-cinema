import React, { useEffect, useState, useRef } from 'react'
import { Link } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { adminApi } from '../../api/adminApi'
import { MediaFileItem, mediaApi } from '../../api/mediaApi'
import AddMediaSection from './AddMediaSection'
import FilesSection from './FilesSection'

export default function AdminDashboard() {
  const { t } = useTranslation()
  const [stats, setStats] = useState<any>(null)
  const [jobs, setJobs] = useState<any[]>([])
  const [errors, setErrors] = useState<any[]>([])
  const [scanning, setScanning] = useState(false)
  const [matching, setMatching] = useState(false)
  const [clearing, setClearing] = useState(false)
  const [cacheCleared, setCacheCleared] = useState(false)
  const [loading, setLoading] = useState(true)
  const [files, setFiles] = useState<MediaFileItem[]>([])
  const pollRef = useRef<ReturnType<typeof setTimeout> | null>(null)

  const fetchStats = async () => {
    const res = await adminApi.getStats()
    setStats(res.data)
  }

  const fetchFiles = () => mediaApi.files().then(res => setFiles(res.data)).catch(() => {})

  // New files are indexed in the background, a few seconds after they arrive.
  const refreshSoon = () => {
    fetchData()
    ;[4000, 15000, 40000].forEach(ms => window.setTimeout(fetchData, ms))
  }

  const fetchData = async () => {
    fetchFiles()
    const [statsRes, jobsRes, errorsRes] = await Promise.allSettled([
      adminApi.getStats(),
      adminApi.getJobs(),
      adminApi.getErrors(),
    ])
    if (statsRes.status === 'fulfilled') setStats(statsRes.value.data)
    if (jobsRes.status === 'fulfilled') setJobs(jobsRes.value.data as any[])
    if (errorsRes.status === 'fulfilled') setErrors(errorsRes.value.data as any[])
    setLoading(false)
  }

  useEffect(() => { fetchData() }, [])

  const startLivePolling = (onDone: () => void) => {
    const poll = () => {
      Promise.all([adminApi.getScanStatus(), adminApi.getStats()])
        .then(([statusRes, statsRes]) => {
          setStats(statsRes.data)
          if (statusRes.data.scanning) {
            pollRef.current = setTimeout(poll, 1500)
          } else {
            onDone()
            fetchData()
          }
        })
        .catch(() => { onDone(); fetchData() })
    }
    pollRef.current = setTimeout(poll, 1000)
  }

  const handleScan = async () => {
    setScanning(true)
    try {
      await adminApi.triggerScan()
      startLivePolling(() => setScanning(false))
    } catch { setScanning(false) }
  }

  const handleMatch = async () => {
    setMatching(true)
    try {
      await adminApi.triggerMatch()
      startLivePolling(() => setMatching(false))
    } catch { setMatching(false) }
  }

  const handleResolveError = async (id: number) => {
    await adminApi.resolveError(id)
    setErrors(e => e.filter(err => err.id !== id))
  }

  const handleClearCache = async () => {
    setClearing(true)
    try {
      await adminApi.clearHlsCache()
      setCacheCleared(true)
      setTimeout(() => setCacheCleared(false), 4000)
    } finally {
      setClearing(false)
    }
  }

  const isBusy = scanning || matching

  const jobStatusColor: Record<string, string> = {
    PENDING: 'text-yellow-400',
    RUNNING: 'text-blue-400',
    COMPLETED: 'text-green-400',
    FAILED: 'text-red-400',
    CANCELLED: 'text-gray-400',
  }

  return (
    <div className="min-h-screen bg-cinema-bg px-6 md:px-10 pt-8 pb-20">
      <div className="max-w-4xl mx-auto">
        <h1 className="text-2xl font-bold text-white mb-8">{t('admin.title')}</h1>

        {/* TMDb key missing warning */}
        {stats && !stats.tmdbKeyConfigured && (
          <div className="bg-yellow-900/40 border border-yellow-700 text-yellow-300 px-4 py-3 rounded-xl mb-6 flex items-center justify-between">
            <div className="flex items-center gap-2">
              <svg className="w-5 h-5 flex-shrink-0" fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" d="M12 9v3.75m-9.303 3.376c-.866 1.5.217 3.374 1.948 3.374h14.71c1.73 0 2.813-1.874 1.948-3.374L13.949 3.378c-.866-1.5-3.032-1.5-3.898 0L2.697 16.126zM12 15.75h.007v.008H12v-.008z" />
              </svg>
              <span className="text-sm">{t('admin.tmdbKeyMissing')}</span>
            </div>
            <Link to="/settings" className="text-yellow-300 hover:text-white text-sm font-semibold underline ml-4 flex-shrink-0">
              {t('settings.title')}
            </Link>
          </div>
        )}

        {/* Stats */}
        {stats && (
          <div className="grid grid-cols-2 md:grid-cols-4 gap-4 mb-8">
            {[
              { label: t('admin.totalFiles'), value: stats.totalMediaFiles },
              { label: t('admin.availableFiles'), value: stats.availableMediaFiles },
              { label: t('admin.unmatchedFiles'), value: stats.unmatchedMediaFiles },
              { label: t('admin.totalTitles'), value: stats.totalTitles },
            ].map(({ label, value }) => (
              <div key={label} className="bg-cinema-surface rounded-2xl p-5">
                <div className={`text-3xl font-bold mb-1 transition-all duration-500 ${isBusy ? 'text-cinema-accent' : 'text-white'}`}>{value}</div>
                <div className="text-cinema-muted text-sm">{label}</div>
              </div>
            ))}
          </div>
        )}

        {/* Actions */}
        <section className="bg-cinema-surface rounded-2xl p-6 mb-6">
          <h2 className="font-semibold text-white mb-4">{t('admin.status')}</h2>
          <div className="flex flex-wrap gap-3">
            <button
              onClick={handleScan}
              disabled={isBusy}
              className="flex items-center gap-2 bg-cinema-accent hover:bg-cinema-accent-hover disabled:opacity-50 text-white font-semibold px-4 py-2 rounded-lg text-sm transition"
            >
              <svg className={`w-4 h-4 ${scanning ? 'animate-spin' : ''}`} fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15" />
              </svg>
              {scanning ? t('admin.scanning') : t('admin.scanLibrary')}
            </button>

            <button
              onClick={handleMatch}
              disabled={isBusy || (stats && !stats.tmdbKeyConfigured)}
              title={stats && !stats.tmdbKeyConfigured ? t('admin.tmdbKeyMissing') : ''}
              className="flex items-center gap-2 bg-cinema-card hover:bg-cinema-border disabled:opacity-50 text-white font-semibold px-4 py-2 rounded-lg text-sm transition"
            >
              <svg className={`w-4 h-4 ${matching ? 'animate-spin' : ''}`} fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" d="M9.813 15.904L9 18.75l-.813-2.846a4.5 4.5 0 00-3.09-3.09L2.25 12l2.846-.813a4.5 4.5 0 003.09-3.09L9 5.25l.813 2.846a4.5 4.5 0 003.09 3.09L15.75 12l-2.846.813a4.5 4.5 0 00-3.09 3.09z" />
              </svg>
              {matching ? t('admin.matching') : t('admin.matchFiles')}
            </button>

            <button
              onClick={handleClearCache}
              disabled={clearing}
              className="flex items-center gap-2 bg-red-900/50 hover:bg-red-800/60 disabled:opacity-50 text-red-300 hover:text-white font-semibold px-4 py-2 rounded-lg text-sm transition"
            >
              <svg className={`w-4 h-4 ${clearing ? 'animate-spin' : ''}`} fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" d="M14.74 9l-.346 9m-4.788 0L9.26 9m9.968-3.21c.342.052.682.107 1.022.166m-1.022-.165L18.16 19.673a2.25 2.25 0 01-2.244 2.077H8.084a2.25 2.25 0 01-2.244-2.077L4.772 5.79m14.456 0a48.108 48.108 0 00-3.478-.397m-12 .562c.34-.059.68-.114 1.022-.165m0 0a48.11 48.11 0 013.478-.397m7.5 0v-.916c0-1.18-.91-2.164-2.09-2.201a51.964 51.964 0 00-3.32 0c-1.18.037-2.09 1.022-2.09 2.201v.916m7.5 0a48.667 48.667 0 00-7.5 0" />
              </svg>
              {t('admin.clearHlsCache')}
            </button>
          </div>
          {cacheCleared && (
            <p className="mt-3 text-green-400 text-sm">{t('admin.clearHlsCacheDone')}</p>
          )}
        </section>

        <AddMediaSection onChanged={refreshSoon} />
        <FilesSection files={files} onChanged={fetchData} />

        {/* Jobs */}
        <section className="bg-cinema-surface rounded-2xl p-6 mb-6">
          <h2 className="font-semibold text-white mb-4">{t('admin.jobs')}</h2>
          {jobs.length === 0 ? (
            <p className="text-cinema-muted text-sm">{t('admin.noJobs')}</p>
          ) : (
            <div className="space-y-2">
              {jobs.map(job => (
                <div key={job.id} className="flex items-center justify-between py-2 border-b border-cinema-border last:border-0">
                  <div>
                    <span className="text-white text-sm font-medium">{job.type}</span>
                    {job.message && <span className="text-cinema-muted text-xs ml-2">{job.message}</span>}
                  </div>
                  <span className={`text-xs font-semibold ${jobStatusColor[job.status] || 'text-gray-400'}`}>
                    {job.status}
                  </span>
                </div>
              ))}
            </div>
          )}
        </section>

        {/* Errors */}
        <section className="bg-cinema-surface rounded-2xl p-6">
          <h2 className="font-semibold text-white mb-4">{t('admin.errors')}</h2>
          {errors.length === 0 ? (
            <p className="text-cinema-muted text-sm">{t('admin.noErrors')}</p>
          ) : (
            <div className="space-y-2">
              {errors.map(err => (
                <div key={err.id} className="flex items-start justify-between py-2 border-b border-cinema-border last:border-0">
                  <div className="flex-1 pr-4">
                    <p className="text-white text-sm font-mono truncate">{err.path}</p>
                    {err.message && <p className="text-red-400 text-xs mt-0.5">{err.message}</p>}
                  </div>
                  <button
                    onClick={() => handleResolveError(err.id)}
                    className="text-cinema-muted text-xs hover:text-white transition flex-shrink-0"
                  >
                    {t('admin.resolveError')}
                  </button>
                </div>
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  )
}
