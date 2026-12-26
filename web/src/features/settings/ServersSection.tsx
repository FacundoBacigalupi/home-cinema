import React, { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { isReachable, normalizeServer, openServer, savedServers, saveServers } from '../../api/servers'

const button = 'px-4 py-2 rounded-lg text-sm font-semibold transition disabled:opacity-50'

export default function ServersSection() {
  const { t } = useTranslation()
  const [servers, setServers] = useState(savedServers)
  const [typed, setTyped] = useState('')
  const [problem, setProblem] = useState('')
  const [busy, setBusy] = useState(false)
  const current = window.location.origin

  const update = (list: string[]) => {
    saveServers(list)
    setServers(savedServers())
  }

  const connect = async (url: string) => {
    setProblem('')
    setBusy(true)
    if (await isReachable(url)) {
      openServer(url)
    } else {
      setProblem(t('settings.serverUnreachable', { url }))
    }
    setBusy(false)
  }

  const add = (event: React.FormEvent) => {
    event.preventDefault()
    const url = normalizeServer(typed)
    if (!url) {
      setProblem(t('settings.serverInvalid'))
      return
    }
    setProblem('')
    setTyped('')
    update(servers.concat(url))
  }

  return (
    <section className="bg-cinema-surface rounded-2xl p-6 mb-4">
      <h2 className="font-semibold text-white mb-2">{t('settings.servers')}</h2>
      <p className="text-cinema-muted text-sm mb-4">{t('settings.serversInfo')}</p>

      <ul className="space-y-2 mb-4">
        {servers.map(url => (
          <li key={url} className="flex flex-wrap items-center gap-2">
            <span className="flex-1 text-white text-sm font-mono break-all">{url.replace(/^http:\/\//, '')}</span>
            {url === current ? (
              <span className="text-green-300 text-sm px-4 py-2">{t('settings.serverCurrent')}</span>
            ) : (
              <>
                <button type="button" disabled={busy} onClick={() => connect(url)}
                  className={`${button} bg-cinema-accent hover:bg-cinema-accent-hover text-white`}>
                  {t('settings.serverUse')}
                </button>
                <button type="button" disabled={busy} onClick={() => update(servers.filter(s => s !== url))}
                  className={`${button} border border-cinema-border text-cinema-muted hover:text-white`}>
                  {t('settings.serverRemove')}
                </button>
              </>
            )}
          </li>
        ))}
      </ul>

      <form onSubmit={add} className="flex flex-wrap gap-2">
        <input
          type="text"
          inputMode="url"
          aria-label={t('settings.serverAddress')}
          placeholder="192.168.1.3:8090"
          autoComplete="off"
          value={typed}
          onChange={e => setTyped(e.target.value)}
          className="flex-1 min-w-0 bg-cinema-card border border-cinema-border text-white rounded-lg px-4 py-2 text-sm focus:outline-none focus:ring-2 focus:ring-cinema-accent"
        />
        <button type="submit" disabled={!typed.trim()}
          className={`${button} bg-cinema-accent hover:bg-cinema-accent-hover text-white`}>
          {t('settings.serverAdd')}
        </button>
      </form>
      {problem && <p role="alert" className="text-red-400 text-sm mt-3">{problem}</p>}
    </section>
  )
}
