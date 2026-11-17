export type ThemeMode = 'day' | 'night'

const STORAGE_KEY = 'ec-color-theme'

export function readStoredTheme(): ThemeMode | null {
  const raw = localStorage.getItem(STORAGE_KEY)
  if (raw === 'day' || raw === 'night') {
    return raw
  }
  return null
}

export function resolveTheme(): ThemeMode {
  const stored = readStoredTheme()
  if (stored) {
    return stored
  }
  if (typeof window !== 'undefined' && window.matchMedia('(prefers-color-scheme: dark)').matches) {
    return 'night'
  }
  return 'day'
}

export function persistTheme(mode: ThemeMode): void {
  localStorage.setItem(STORAGE_KEY, mode)
}

export function oppositeTheme(mode: ThemeMode): ThemeMode {
  return mode === 'day' ? 'night' : 'day'
}