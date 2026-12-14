import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { fetchMe } from './api/auth.ts'
import {
  handleProtectedApiFailure,
  isAppApiCsrfForbidden,
} from './authProtectedApi.ts'
import {
  markAuthSessionEnded,
  markAuthSessionEstablished,
} from './authSessionController.ts'

vi.mock('./api/auth.ts', async (importOriginal) => {
  const actual = await importOriginal<typeof import('./api/auth.ts')>()
  return {
    ...actual,
    fetchMe: vi.fn(),
  }
})

describe('authProtectedApi', () => {
  beforeEach(() => {
    markAuthSessionEnded()
    vi.mocked(fetchMe).mockReset()
  })

  afterEach(() => {
    vi.clearAllMocks()
  })

  it('detects app CSRF forbidden messages', () => {
    expect(isAppApiCsrfForbidden(403, 'Invalid CSRF token')).toBe(true)
    expect(isAppApiCsrfForbidden(403, 'Forbidden')).toBe(false)
  })

  it('confirms CSRF 403 with /me before session expiry', async () => {
    markAuthSessionEstablished()
    vi.mocked(fetchMe).mockResolvedValue({ status: 'unauthenticated' })
    const handled = await handleProtectedApiFailure(403, 'Invalid CSRF token')
    expect(handled).toBe(true)
  })

  it('does not logout on CSRF 403 when /me is still authenticated', async () => {
    markAuthSessionEstablished()
    vi.mocked(fetchMe).mockResolvedValue({
      status: 'authenticated',
      user: {
        id: 1,
        loginId: 'a',
        nickname: null,
        todayEmotionPublic: false,
      },
    })
    const handled = await handleProtectedApiFailure(403, 'Invalid CSRF token')
    expect(handled).toBe(false)
  })
})