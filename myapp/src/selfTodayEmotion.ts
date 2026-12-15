import { fetchSelfTodayEmotion } from './api/diaries.ts'

export type SelfTodayEmotionDisplay = string | undefined

export type FetchSelfTodayEmotionForDisplayResult =
  | { ok: true; display: SelfTodayEmotionDisplay }
  | { ok: false; status: number }

/**
 * Resolves AuthorTodayEmotionLine input for the signed-in user (server Asia/Seoul rules).
 * undefined — 비공개, '' — 공개·오늘 일기 없음, string — 감정 라벨
 */
export async function fetchSelfTodayEmotionForDisplay(): Promise<FetchSelfTodayEmotionForDisplayResult> {
  const result = await fetchSelfTodayEmotion()
  if (!result.ok) {
    return result
  }
  if (!result.data.todayEmotionPublic) {
    return { ok: true, display: undefined }
  }
  return { ok: true, display: result.data.authorTodayEmotion ?? '' }
}