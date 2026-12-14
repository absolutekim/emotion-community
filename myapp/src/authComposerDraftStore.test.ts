import { describe, expect, it } from 'vitest'
import {
  AUTH_DRAFT_MAX_AGE_MS,
  discardAllAuthComposeDrafts,
  discardAuthComposeDraftsForOtherUser,
  resetAuthDraftMaxAgeMsForTests,
  setAuthDraftMaxAgeMsForTests,
  stashCommunityComposeDraft,
  stashDiaryComposeDraft,
  takeCommunityComposeDraftForUser,
  takeDiaryComposeDraftForUser,
} from './authComposerDraftStore.ts'

describe('authComposerDraftStore', () => {
  it('restores diary draft only for the same user', () => {
    stashDiaryComposeDraft(1, 'hello')
    expect(takeDiaryComposeDraftForUser(2)).toBeNull()
    expect(takeDiaryComposeDraftForUser(1)).toBe('hello')
  })

  it('discards drafts for other users on switch', () => {
    stashDiaryComposeDraft(1, 'a')
    stashCommunityComposeDraft(1, 't', 'b')
    discardAuthComposeDraftsForOtherUser(2)
    expect(takeDiaryComposeDraftForUser(1)).toBeNull()
    expect(takeCommunityComposeDraftForUser(1)).toBeNull()
  })

  it('expires drafts after max age', () => {
    const now = 1_000_000
    stashDiaryComposeDraft(1, 'old', now)
    expect(takeDiaryComposeDraftForUser(1, now + AUTH_DRAFT_MAX_AGE_MS + 1)).toBeNull()
  })

  it('expires drafts when max age is shortened in tests', () => {
    setAuthDraftMaxAgeMsForTests(60_000)
    try {
      const now = 2_000_000
      stashDiaryComposeDraft(1, 'ttl', now)
      stashCommunityComposeDraft(1, 't', 'b', now)
      expect(takeDiaryComposeDraftForUser(1, now + 60_001)).toBeNull()
      expect(takeCommunityComposeDraftForUser(1, now + 60_001)).toBeNull()
    } finally {
      resetAuthDraftMaxAgeMsForTests()
    }
  })

  it('discardAll clears everything', () => {
    stashDiaryComposeDraft(1, 'x')
    discardAllAuthComposeDrafts()
    expect(takeDiaryComposeDraftForUser(1)).toBeNull()
  })
})