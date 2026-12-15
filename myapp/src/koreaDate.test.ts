import { describe, expect, it } from 'vitest'
import { koreaLocalDateKey, msUntilKoreaMidnight } from './koreaDate.ts'

describe('koreaLocalDateKey', () => {
  it('uses Asia/Seoul regardless of system offset', () => {
    const instant = new Date('2024-12-31T14:59:59.000Z')
    expect(koreaLocalDateKey(instant)).toBe('2024-12-31')
    expect(koreaLocalDateKey(new Date('2024-12-31T15:00:00.000Z'))).toBe('2025-01-01')
  })
})

describe('msUntilKoreaMidnight', () => {
  it('is positive and bounded for a known instant', () => {
    const from = new Date('2024-06-15T10:00:00.000Z')
    const ms = msUntilKoreaMidnight(from)
    expect(ms).toBeGreaterThan(0)
    expect(ms).toBeLessThanOrEqual(48 * 60 * 60 * 1000)
  })
})