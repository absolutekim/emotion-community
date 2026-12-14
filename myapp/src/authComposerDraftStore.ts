/** In-memory draft recovery after session loss (never persisted to storage). */

export const AUTH_DRAFT_MAX_AGE_MS = 30 * 60 * 1000

export type DiaryComposeDraft = {
  userId: number
  content: string
  savedAt: number
}

export type CommunityComposeDraft = {
  userId: number
  title: string
  body: string
  savedAt: number
}

let diaryDraft: DiaryComposeDraft | null = null
let communityComposeDraft: CommunityComposeDraft | null = null
let draftMaxAgeMs = AUTH_DRAFT_MAX_AGE_MS

function isExpired(savedAt: number, now = Date.now()): boolean {
  return now - savedAt > draftMaxAgeMs
}

export function setAuthDraftMaxAgeMsForTests(maxAgeMs: number): void {
  draftMaxAgeMs = maxAgeMs
}

export function resetAuthDraftMaxAgeMsForTests(): void {
  draftMaxAgeMs = AUTH_DRAFT_MAX_AGE_MS
}

export function stashDiaryComposeDraft(userId: number, content: string, now = Date.now()): void {
  const trimmed = content.trim()
  if (!trimmed) {
    diaryDraft = null
    return
  }
  diaryDraft = { userId, content: trimmed, savedAt: now }
}

export function takeDiaryComposeDraftForUser(userId: number, now = Date.now()): string | null {
  if (!diaryDraft || diaryDraft.userId !== userId || isExpired(diaryDraft.savedAt, now)) {
    return null
  }
  const content = diaryDraft.content
  diaryDraft = null
  return content
}

export function stashCommunityComposeDraft(
  userId: number,
  title: string,
  body: string,
  now = Date.now(),
): void {
  const trimmedTitle = title.trim()
  const trimmedBody = body.trim()
  if (!trimmedTitle && !trimmedBody) {
    communityComposeDraft = null
    return
  }
  communityComposeDraft = {
    userId,
    title: trimmedTitle,
    body: trimmedBody,
    savedAt: now,
  }
}

export function takeCommunityComposeDraftForUser(
  userId: number,
  now = Date.now(),
): { title: string; body: string } | null {
  if (
    !communityComposeDraft ||
    communityComposeDraft.userId !== userId ||
    isExpired(communityComposeDraft.savedAt, now)
  ) {
    return null
  }
  const { title, body } = communityComposeDraft
  communityComposeDraft = null
  return { title, body }
}

export function discardAllAuthComposeDrafts(): void {
  diaryDraft = null
  communityComposeDraft = null
}

export function discardAuthComposeDraftsForOtherUser(userId: number): void {
  if (diaryDraft && diaryDraft.userId !== userId) {
    diaryDraft = null
  }
  if (communityComposeDraft && communityComposeDraft.userId !== userId) {
    communityComposeDraft = null
  }
}