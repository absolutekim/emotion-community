import { DIARY_CONTENT_MAX_CHARS } from './diaryContentLimits.ts'

export function messageForAnalyzeHttpError(status: number, bodyMessage: string | null, retryAfter: string | null): string {
  if (status === 400 && bodyMessage?.includes('maximum length')) {
    return `일기 본문은 최대 ${DIARY_CONTENT_MAX_CHARS}자까지 입력할 수 있습니다.`
  }
  if (status === 429) {
    const seconds = retryAfter ? Number.parseInt(retryAfter, 10) : Number.NaN
    if (Number.isFinite(seconds) && seconds > 0) {
      return `요청이 많습니다. ${seconds}초 후에 다시 시도해 주세요.`
    }
    return '요청이 많습니다. 잠시 후 다시 시도해 주세요.'
  }
  if (status === 503) {
    return '감정 분석 서버를 사용할 수 없습니다. 잠시 후 다시 시도해 주세요.'
  }
  return '감정 분석에 실패했습니다. 다시 시도해 주세요.'
}

export function messageForDiaryContentRejection(apiMessage: string | null): string | null {
  if (apiMessage?.includes('maximum length')) {
    return `일기 본문은 최대 ${DIARY_CONTENT_MAX_CHARS}자까지 입력할 수 있습니다.`
  }
  return null
}

export async function readApiErrorMessage(response: Response): Promise<string | null> {
  try {
    const data: unknown = await response.json()
    if (typeof data === 'object' && data !== null && 'message' in data) {
      const value = (data as { message: unknown }).message
      return typeof value === 'string' ? value : null
    }
  } catch {
    // ignore
  }
  return null
}