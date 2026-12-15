import { afterEach, describe, expect, it, vi } from 'vitest'
import { fetchSelfTodayEmotionForDisplay } from './selfTodayEmotion.ts'

afterEach(() => {
  vi.restoreAllMocks()
})

describe('fetchSelfTodayEmotionForDisplay', () => {
  it('maps private users to undefined display', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: true,
        status: 200,
        json: async () => ({ todayEmotionPublic: false, authorTodayEmotion: null }),
      }),
    )
    const result = await fetchSelfTodayEmotionForDisplay()
    expect(result).toEqual({ ok: true, display: undefined })
  })

  it('maps public empty diary to empty string', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: true,
        status: 200,
        json: async () => ({ todayEmotionPublic: true, authorTodayEmotion: '' }),
      }),
    )
    const result = await fetchSelfTodayEmotionForDisplay()
    expect(result).toEqual({ ok: true, display: '' })
  })

  it('does not treat HTTP errors as empty diary', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue({
        ok: false,
        status: 500,
      }),
    )
    const result = await fetchSelfTodayEmotionForDisplay()
    expect(result).toEqual({ ok: false, status: 500 })
  })
})