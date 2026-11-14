import { describe, expect, it } from 'vitest'
import { formatCommunityListDate } from './communityListDisplay.ts'

describe('formatCommunityListDate', () => {
  it('formats in YYYY.MM.DD using Seoul calendar date', () => {
    expect(formatCommunityListDate('2026-12-04T04:15:20.000Z')).toBe('2026.12.04')
  })
})