import { fetchDiaryCalendarMonth } from './api/diaries.ts'
import { diaryDisplayTimeZone, diaryLocalDateKey } from './diaryDate.ts'
import type { UserResponse } from './api/auth.ts'

export function todayLocalDateKey(timeZone: string = diaryDisplayTimeZone()): string {
  return new Intl.DateTimeFormat('en-CA', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(new Date())
}

/**
 * Resolves AuthorTodayEmotionLine input for the signed-in user.
 * undefined — 비공개, '' — 공개·오늘 일기 없음, string — 감정 라벨
 */
export async function fetchSelfTodayEmotionForDisplay(
  authUser: Pick<UserResponse, 'todayEmotionPublic'>,
): Promise<string | undefined> {
  if (!authUser.todayEmotionPublic) {
    return undefined
  }
  const now = new Date()
  const year = now.getFullYear()
  const month = now.getMonth() + 1
  const result = await fetchDiaryCalendarMonth(year, month)
  if (!result.ok) {
    return ''
  }
  const timeZone = diaryDisplayTimeZone()
  const todayKey = todayLocalDateKey(timeZone)
  for (const entry of result.data) {
    if (diaryLocalDateKey(entry.createdAt, timeZone) === todayKey) {
      return entry.emotion ?? ''
    }
  }
  return ''
}