import type { TFunction } from 'i18next'

/** The server answers a refused action with a code. */
export function errorText(t: TFunction, error: unknown): string {
  const code = (error as { response?: { data?: { code?: string } } })?.response?.data?.code
  return t([`media.errors.${code}`, 'media.errors.OTHER'])
}
