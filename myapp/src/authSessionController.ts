import { createAuthSessionBroadcast, type AuthSessionBroadcastApi } from './authSessionBroadcast.ts'

export const SESSION_EXPIRED_TOAST_MESSAGE =
  '로그인 시간이 만료되었습니다. 다시 로그인해 주세요.'

export const SESSION_EXPIRED_LOGIN_NOTICE = SESSION_EXPIRED_TOAST_MESSAGE

export type AuthSessionControllerListener = {
  onSessionExpired: () => void
  onAuthSyncSilent: () => void
  onPasswordChangedRemotely: () => void
  onAccountWithdrawnRemotely: () => void
}

let establishedSession = false
let sessionEpoch = 0
let handlingUnauthorized = false
let expiredReported = false
let broadcastApi: AuthSessionBroadcastApi | null = null
const listeners = new Set<AuthSessionControllerListener>()

function emitSessionExpired(): void {
  for (const listener of listeners) {
    listener.onSessionExpired()
  }
}

function emitAuthSyncSilent(): void {
  for (const listener of listeners) {
    listener.onAuthSyncSilent()
  }
}

function emitPasswordChangedRemotely(): void {
  for (const listener of listeners) {
    listener.onPasswordChangedRemotely()
  }
}

function emitAccountWithdrawnRemotely(): void {
  for (const listener of listeners) {
    listener.onAccountWithdrawnRemotely()
  }
}

export function getAuthSessionEpoch(): number {
  return sessionEpoch
}

export function bumpAuthSessionEpoch(): number {
  sessionEpoch += 1
  return sessionEpoch
}

export function markAuthSessionEstablished(): void {
  establishedSession = true
  expiredReported = false
}

export function markAuthSessionEnded(options?: { preserveExpiredReport?: boolean }): void {
  establishedSession = false
  if (!options?.preserveExpiredReport) {
    expiredReported = false
  }
  bumpAuthSessionEpoch()
}

export function isAuthSessionEstablished(): boolean {
  return establishedSession
}

export function subscribeAuthSessionController(listener: AuthSessionControllerListener): () => void {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

export function initAuthSessionBroadcast(): () => void {
  broadcastApi?.dispose()
  broadcastApi = createAuthSessionBroadcast({
    onAuthSyncFromOtherTab: () => emitAuthSyncSilent(),
    onPasswordChangedFromOtherTab: () => emitPasswordChangedRemotely(),
    onAccountWithdrawnFromOtherTab: () => emitAccountWithdrawnRemotely(),
  })
  return () => {
    broadcastApi?.dispose()
    broadcastApi = null
  }
}

export function notifyAuthSessionChangedExternally(): void {
  broadcastApi?.postAuthSync()
}

export function notifyPasswordChangedExternally(): void {
  broadcastApi?.postPasswordChanged()
}

export function notifyAccountWithdrawnExternally(): void {
  emitAccountWithdrawnRemotely()
  broadcastApi?.postAccountWithdrawn()
}

/**
 * Reports loss of authentication on a protected API after the client had an established session.
 * Returns true when the event was consumed (including deduplicated in-flight handling).
 */
export function reportProtectedApiUnauthorized(): boolean {
  if (expiredReported) {
    return true
  }
  if (!establishedSession) {
    return false
  }
  if (handlingUnauthorized) {
    return true
  }
  handlingUnauthorized = true
  try {
    expiredReported = true
    markAuthSessionEnded({ preserveExpiredReport: true })
    emitSessionExpired()
    broadcastApi?.postAuthSync()
    return true
  } finally {
    handlingUnauthorized = false
  }
}

export function shouldTreatMeAsSessionExpiry(wasEstablished: boolean, meAuthenticated: boolean): boolean {
  return wasEstablished && !meAuthenticated
}