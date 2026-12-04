const STORAGE_KEY = 'ec-auth-return-to'

export const OPEN_LOGIN_EVENT = 'ec-open-login'

export function setAuthReturnTo(path: string): void {
  sessionStorage.setItem(STORAGE_KEY, path)
}

export function consumeAuthReturnTo(): string | null {
  const path = sessionStorage.getItem(STORAGE_KEY)
  if (path) {
    sessionStorage.removeItem(STORAGE_KEY)
  }
  return path
}

export function dispatchOpenLogin(): void {
  window.dispatchEvent(new CustomEvent(OPEN_LOGIN_EVENT))
}