import { afterEach, describe, expect, it, vi } from 'vitest'
import {
  getAuthSessionEpoch,
  markAuthSessionEnded,
  markAuthSessionEstablished,
} from './authSessionController.ts'

describe('withdraw stale /me guard', () => {
  afterEach(() => {
    markAuthSessionEnded()
  })

  it('bumps epoch when session ends so late authenticated /me can be ignored', async () => {
    markAuthSessionEstablished()
    const epochBefore = getAuthSessionEpoch()
    markAuthSessionEnded()
    expect(getAuthSessionEpoch()).toBeGreaterThan(epochBefore)
  })
})