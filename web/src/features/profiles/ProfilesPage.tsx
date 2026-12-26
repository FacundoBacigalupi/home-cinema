import React, { useCallback, useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import clsx from 'clsx'
import { profilesApi, type Profile } from '../../api/profilesApi'
import { clearProfileId, getProfileId, setProfileId } from '../../api/profile'

export default function ProfilesPage() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const [profiles, setProfiles] = useState<Profile[]>([])
  const [name, setName] = useState('')
  const [managing, setManaging] = useState(false)
  const [error, setError] = useState('')
  const containerRef = useRef<HTMLDivElement>(null)

  const load = useCallback(async () => {
    try {
      const { data } = await profilesApi.list()
      setProfiles(data)
    } catch {
      setError(t('error.generic'))
    }
  }, [t])

  useEffect(() => { load() }, [load])

  // Start on the current profile so a remote control can pick right away.
  const focused = useRef(false)
  useEffect(() => {
    if (focused.current || profiles.length === 0) return
    focused.current = true
    containerRef.current?.querySelector<HTMLElement>('[data-current="true"]')?.focus()
  }, [profiles])

  const currentId = profiles.find(p => String(p.id) === getProfileId())?.id
    ?? profiles.find(p => p.isMain)?.id

  // Arrow keys walk through the controls, for TV remotes.
  const handleKeyDown = (e: React.KeyboardEvent) => {
    const step = { ArrowRight: 1, ArrowDown: 1, ArrowLeft: -1, ArrowUp: -1 }[e.key]
    if (!step) return
    const inInput = e.target instanceof HTMLInputElement
    if (inInput && (e.key === 'ArrowLeft' || e.key === 'ArrowRight')) return
    const items = Array.from(containerRef.current?.querySelectorAll<HTMLElement>('button, input') ?? [])
    const next = items[items.indexOf(e.target as HTMLElement) + step]
    if (next) {
      e.preventDefault()
      next.focus()
    }
  }

  const choose = (profile: Profile) => {
    setProfileId(profile.id)
    navigate('/')
  }

  const create = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!name.trim()) return
    setError('')
    try {
      await profilesApi.create(name.trim())
      setName('')
      await load()
    } catch (err: any) {
      setError(err?.response?.status === 409 ? t('profiles.nameUsed') : t('error.generic'))
    }
  }

  const remove = async (profile: Profile) => {
    if (!window.confirm(t('profiles.confirmDelete', { name: displayName(profile) }))) return
    await profilesApi.remove(profile.id)
    if (String(profile.id) === getProfileId()) clearProfileId()
    await load()
  }

  // The first profile is created by the server as "system".
  const displayName = (p: Profile) => (p.isMain && p.name === 'system' ? t('profiles.main') : p.name)

  return (
    <div className="min-h-screen bg-cinema-bg px-6 md:px-10 pt-16 pb-20">
      <div ref={containerRef} onKeyDown={handleKeyDown} className="max-w-3xl mx-auto text-center">
        <h1 className="text-3xl font-bold text-white mb-10">{t('profiles.title')}</h1>

        <div className="flex flex-wrap justify-center gap-6 mb-10">
          {profiles.map(p => (
            <div key={p.id} className="flex flex-col items-center gap-2">
              <button
                data-current={p.id === currentId}
                onClick={() => choose(p)}
                className="group flex flex-col items-center gap-3 focus:outline-none"
              >
                <span className={clsx(
                  'w-28 h-28 rounded-2xl flex items-center justify-center text-4xl font-bold text-white border-4 transition',
                  'bg-cinema-card group-hover:border-white group-focus:border-cinema-accent group-focus:scale-105',
                  p.id === currentId ? 'border-cinema-accent/50' : 'border-transparent'
                )}>
                  {displayName(p).charAt(0).toUpperCase()}
                </span>
                <span className="text-cinema-muted group-hover:text-white group-focus:text-white">{displayName(p)}</span>
              </button>
              {managing && !p.isMain && (
                <button onClick={() => remove(p)}
                  className="text-sm text-red-400 rounded px-2 py-1 focus:outline-none focus:ring-2 focus:ring-cinema-accent">
                  {t('profiles.delete')}
                </button>
              )}
            </div>
          ))}
        </div>

        {error && <p className="text-red-400 mb-4">{error}</p>}

        <form onSubmit={create} className="flex justify-center gap-3 mb-6">
          <input
            value={name}
            onChange={e => setName(e.target.value)}
            maxLength={24}
            placeholder={t('profiles.namePlaceholder')}
            className="bg-cinema-card border border-cinema-border text-white rounded-lg px-4 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-cinema-accent"
          />
          <button type="submit"
            className="bg-cinema-accent hover:bg-cinema-accent-hover text-white font-semibold px-4 py-2 rounded-lg text-sm focus:outline-none focus:ring-2 focus:ring-white">
            {t('profiles.add')}
          </button>
        </form>

        {profiles.length > 1 && (
          <button onClick={() => setManaging(m => !m)}
            className="text-cinema-muted hover:text-white text-sm rounded px-3 py-1 focus:outline-none focus:ring-2 focus:ring-cinema-accent">
            {managing ? t('profiles.done') : t('profiles.manage')}
          </button>
        )}
      </div>
    </div>
  )
}
