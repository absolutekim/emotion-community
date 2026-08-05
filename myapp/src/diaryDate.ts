/** Same local calendar day as the diary list (`toLocaleString` / browser locale). */
export function diaryDisplayTimeZone(): string {
  return Intl.DateTimeFormat().resolvedOptions().timeZone
}

export function diaryLocalDateKey(iso: string, timeZone: string = diaryDisplayTimeZone()): string {
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) {
    return iso
  }
  return new Intl.DateTimeFormat('en-CA', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(date)
}

export function diaryBelongsToMonth(
  iso: string,
  year: number,
  month: number,
  timeZone: string = diaryDisplayTimeZone(),
): boolean {
  const key = diaryLocalDateKey(iso, timeZone)
  const [y, m] = key.split('-').map((part) => Number.parseInt(part, 10))
  return y === year && m === month
}