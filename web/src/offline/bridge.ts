/**
 * The TV app's offline mode: this same web app, packed inside the APK and shown while the server
 * does not answer. The app exposes `window.HomeCinema` only there.
 */
export interface Bridge {
  /** JSON: { key, region, language, library, requested }. */
  config(): string
  /** JSON array of the requests waiting to be sent to the server. */
  pending(): string
  add(entry: string): void
  remove(externalId: string, type: string): void
  /** Opens the server again. */
  retry(): void
  /** Opens the app's server address screen. */
  settings(): void
}

declare global {
  interface Window {
    HomeCinema?: Bridge
    serverIsBack?: () => void
    offlineBack?: () => boolean | 'exit'
  }
}

export const bridge = window.HomeCinema
export const offline = !!bridge
