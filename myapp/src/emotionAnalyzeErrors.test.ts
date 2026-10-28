import { describe, expect, it } from 'vitest'
import { messageForAnalyzeHttpError, messageForDiaryContentRejection } from './emotionAnalyzeErrors.ts'

describe('messageForAnalyzeHttpError', () => {
  it('maps length 400 to Korean limit hint', () => {
    expect(messageForAnalyzeHttpError(400, 'Content exceeds maximum length of 4000 characters', null)).toBe(
      '일기 본문은 최대 4000자까지 입력할 수 있습니다.',
    )
  })

  it('maps 429 with Retry-After', () => {
    expect(messageForAnalyzeHttpError(429, null, '12')).toBe('요청이 많습니다. 12초 후에 다시 시도해 주세요.')
  })

  it('maps diary update length rejection', () => {
    expect(messageForDiaryContentRejection('Content exceeds maximum length of 4000 characters')).toBe(
      '일기 본문은 최대 4000자까지 입력할 수 있습니다.',
    )
  })
})