const STORAGE_KEY = 'ec-auth-return-to'

export const OPEN_LOGIN_EVENT = 'ec-open-login'

const ALLOWED_RETURN_PREFIXES = ['/mypage', '/community'] as const

export function isSafeAuthReturnPath(path: string): boolean {
  if (!path.startsWith('/') || path.startsWith('//')) {
    return false
  }
  if (path.includes('://') || path.includes('\\')) {
    return false
  }
  if (path === '/') {
    return true
  }
  return ALLOWED_RETURN_PREFIXES.some(
    (prefix) => path === prefix || path.startsWith(`${prefix}/`),
  )
}

export function setAuthReturnTo(path: string): void {
  if (!isSafeAuthReturnPath(path)) {
    return
  }
  sessionStorage.setItem(STORAGE_KEY, path)
}

export function peekAuthReturnTo(): string | null {
  const path = sessionStorage.getItem(STORAGE_KEY)
  if (!path || !isSafeAuthReturnPath(path)) {
    return null
  }
  return path
}

export function clearAuthReturnTo(): void {
  sessionStorage.removeItem(STORAGE_KEY)
}

export function consumeAuthReturnTo(): string | null {
  const path = peekAuthReturnTo()
  if (path) {
    sessionStorage.removeItem(STORAGE_KEY)
  }
  return path
}

export function dispatchOpenLogin(): void {
  window.dispatchEvent(new CustomEvent(OPEN_LOGIN_EVENT))
}

/** Drop pending return navigation when the user leaves the intended login flow. */
export function clearAuthReturnToUnlessMatchesPath(pathname: string): void {
  const pending = peekAuthReturnTo()
  if (!pending) {
    return
  }
  if (pathname === pending) {
    return
  }
  clearAuthReturnTo()
}