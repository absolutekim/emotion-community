/** Pure auth-boundary rules used by DiaryPage (unit-tested without React). */

export function shouldResetComposerOnUserSwitch(
  previousUserId: number | null,
  nextUserId: number | null,
): boolean {
  return previousUserId !== null && nextUserId !== null && previousUserId !== nextUserId
}

export function shouldDropStaleAnalyzeResult(
  revisionAtSubmit: number,
  revisionNow: number,
  userIdAtSubmit: number | null,
  userIdNow: number | null,
): boolean {
  return revisionAtSubmit !== revisionNow || userIdAtSubmit !== userIdNow
}