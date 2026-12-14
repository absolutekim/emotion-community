import { fetchMe } from './api/auth.ts'
import {
  isAuthSessionEstablished,
  reportProtectedApiUnauthorized,
} from './authSessionController.ts'

/** Application API 403 from Spring CSRF guard (not S3 or resource ownership). */
export function isAppApiCsrfForbidden(
  status: number | undefined,
  message?: string | null,
): boolean {
  if (status !== 403) {
    return false
  }
  const text = message ?? ''
  return text.includes('CSRF') || text.includes('Invalid CSRF')
}

/**
 * Handles protected app API failures. Returns true when the caller should stop
 * (session expiry was applied). Never treats S3 PUT/GET 403 as session loss.
 */
export async function handleProtectedApiFailure(
  status: number | undefined,
  message?: string | null,
): Promise<boolean> {
  if (status === 401) {
    return reportProtectedApiUnauthorized()
  }
  if (isAppApiCsrfForbidden(status, message)) {
    if (!isAuthSessionEstablished()) {
      return false
    }
    const me = await fetchMe()
    if (me.status === 'unauthenticated') {
      return reportProtectedApiUnauthorized()
    }
    return false
  }
  return false
}

/** @deprecated prefer handleProtectedApiFailure when message may be available */
export function handleProtectedApiUnauthorized(status: number | undefined): boolean {
  if (status !== 401) {
    return false
  }
  return reportProtectedApiUnauthorized()
}