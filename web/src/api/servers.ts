/**
 * Addresses of the HomeCinema servers this device has used. Browser storage is private to one
 * address, so the list travels in the URL when switching and is never typed twice.
 */
const KEY = 'homecinema.servers'
const HASH = '#servers='

/** "192.168.1.5" becomes "http://192.168.1.5:8090"; null when it is not an address. */
export function normalizeServer(typed: string): string | null {
  const text = typed.trim().replace(/\/+$/, '')
  const match = /^(https?:\/\/)?([a-z0-9.-]+|\[[0-9a-f:]+\])(:\d{1,5})?$/i.exec(text)
  if (!match) return null
  const scheme = (match[1] || 'http://').toLowerCase()
  const port = match[3] || (match[1] ? '' : ':8090')
  return scheme + match[2].toLowerCase() + port
}

export function savedServers(): string[] {
  try {
    const list = JSON.parse(localStorage.getItem(KEY) || '[]')
    return Array.isArray(list) ? list.filter((url): url is string => typeof url === 'string') : []
  } catch {
    return []
  }
}

export function saveServers(list: string[]) {
  const unique = list.filter((url, index) => list.indexOf(url) === index)
  localStorage.setItem(KEY, JSON.stringify(unique))
}

/** Run once at startup: takes over a list carried in the URL and records the current address. */
export function initServers() {
  if (window.location.hash.indexOf(HASH) === 0) {
    try {
      const carried: unknown = JSON.parse(decodeURIComponent(window.location.hash.slice(HASH.length)))
      if (Array.isArray(carried)) {
        saveServers(carried.map(url => normalizeServer(String(url))).filter((url): url is string => !!url))
      }
    } catch {
      // A damaged link only means the list is not carried over.
    }
    window.history.replaceState(null, '', window.location.pathname + window.location.search)
  }
  saveServers(savedServers().concat(window.location.origin))
}

/** Whether something answers there. The reply itself cannot be read from another address. */
export function isReachable(url: string): Promise<boolean> {
  if (!window.fetch) return Promise.resolve(true)
  return new Promise(resolve => {
    const timer = window.setTimeout(() => resolve(false), 4000)
    window.fetch(url + '/api/v1/health', { mode: 'no-cors', cache: 'no-store' }).then(
      () => { window.clearTimeout(timer); resolve(true) },
      () => { window.clearTimeout(timer); resolve(false) },
    )
  })
}

export function openServer(url: string) {
  window.location.href = url + '/settings' + HASH + encodeURIComponent(JSON.stringify(savedServers()))
}
