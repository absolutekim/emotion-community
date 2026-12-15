import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import {
  getAuthSessionEpoch,
  initAuthSessionBroadcast,
  markAuthSessionEnded,
  markAuthSessionEstablished,
  reportProtectedApiUnauthorized,
  subscribeAuthSessionController,
} from './authSessionController.ts'

describe('authSessionController', () => {
  beforeEach(() => {
    markAuthSessionEnded()
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('does not report unauthorized before an established session', () => {
    const expired = vi.fn()
    subscribeAuthSessionController({
      onSessionExpired: expired,
      onAuthSyncSilent: vi.fn(),
      onPasswordChangedRemotely: vi.fn(),
      onAccountWithdrawnRemotely: vi.fn(),
    })
    expect(reportProtectedApiUnauthorized()).toBe(false)
    expect(expired).not.toHaveBeenCalled()
  })

  it('deduplicates concurrent protected 401 handling', () => {
    const expired = vi.fn()
    subscribeAuthSessionController({
      onSessionExpired: expired,
      onAuthSyncSilent: vi.fn(),
      onPasswordChangedRemotely: vi.fn(),
      onAccountWithdrawnRemotely: vi.fn(),
    })
    markAuthSessionEstablished()
  const epochBefore = getAuthSessionEpoch()

    expect(reportProtectedApiUnauthorized()).toBe(true)
    expect(reportProtectedApiUnauthorized()).toBe(true)
    expect(expired).toHaveBeenCalledTimes(1)
    expect(getAuthSessionEpoch()).toBeGreaterThan(epochBefore)
  })
})