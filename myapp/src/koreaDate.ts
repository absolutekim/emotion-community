/** Korea calendar day for today-emotion (matches server Asia/Seoul). */
export const KOREA_TIME_ZONE = 'Asia/Seoul'

export function koreaLocalDateKey(date: Date = new Date()): string {
  return new Intl.DateTimeFormat('en-CA', {
    timeZone: KOREA_TIME_ZONE,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(date)
}

/** Milliseconds until the next Korea local midnight (exclusive of the instant itself). */
export function msUntilKoreaMidnight(from: Date = new Date()): number {
  const todayKey = koreaLocalDateKey(from)
  const start = from.getTime()
  let lo = start
  let hi = start + 48 * 60 * 60 * 1000
  while (lo < hi) {
    const mid = Math.floor((lo + hi) / 2)
    if (koreaLocalDateKey(new Date(mid)) === todayKey) {
      lo = mid + 1
    } else {
      hi = mid
    }
  }
  return Math.max(1, lo - start)
}