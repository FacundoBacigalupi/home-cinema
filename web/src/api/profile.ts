// The chosen profile lives in this browser only, so each TV or phone keeps its own.
const KEY = 'homecinema.profile'

export const getProfileId = (): string | null => localStorage.getItem(KEY)

export const setProfileId = (id: number) => localStorage.setItem(KEY, String(id))

export const clearProfileId = () => localStorage.removeItem(KEY)
