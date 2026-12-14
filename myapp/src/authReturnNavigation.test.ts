import { beforeEach, describe, expect, it } from 'vitest'
import {
  clearAuthReturnTo,
  clearAuthReturnToUnlessMatchesPath,
  consumeAuthReturnTo,
  isSafeAuthReturnPath,
  peekAuthReturnTo,
  setAuthReturnTo,
} from './authReturnNavigation.ts'

describe('authReturnNavigation', () => {
  beforeEach(() => {
    sessionStorage.clear()
  })

  it('accepts only safe internal paths', () => {
    expect(isSafeAuthReturnPath('/community/posts/new')).toBe(true)
    expect(isSafeAuthReturnPath('https://evil.example')).toBe(false)
    expect(isSafeAuthReturnPath('//evil.example')).toBe(false)
  })

  it('clears return target when navigating away from the intended path', () => {
    setAuthReturnTo('/community/posts/new')
    clearAuthReturnToUnlessMatchesPath('/mypage')
    expect(peekAuthReturnTo()).toBeNull()
  })

  it('keeps return target while on the intended path', () => {
    setAuthReturnTo('/community/posts/new')
    clearAuthReturnToUnlessMatchesPath('/community/posts/new')
    expect(peekAuthReturnTo()).toBe('/community/posts/new')
  })

  it('consume removes stored path once', () => {
    setAuthReturnTo('/community/posts/new')
    expect(consumeAuthReturnTo()).toBe('/community/posts/new')
    expect(peekAuthReturnTo()).toBeNull()
  })

  it('clearAuthReturnTo removes pending navigation', () => {
    setAuthReturnTo('/community/posts/new')
    clearAuthReturnTo()
    expect(peekAuthReturnTo()).toBeNull()
  })
})