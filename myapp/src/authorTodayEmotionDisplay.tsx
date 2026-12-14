import { resolveEmotionDisplay } from './emotionCatalog.ts'

type AuthorTodayEmotionLineProps = {
  /** null/undefined — 비공개(영역 숨김), '' — 공개·오늘 일기 없음 */
  authorTodayEmotion?: string | null
  variant?: 'full' | 'compact'
}

export function AuthorTodayEmotionLine({
  authorTodayEmotion,
  variant = 'full',
}: AuthorTodayEmotionLineProps) {
  if (authorTodayEmotion === undefined || authorTodayEmotion === null) {
    return null
  }
  if (authorTodayEmotion === '') {
    return (
      <span className="author-today-emotion" aria-label="오늘의 감정 없음">
        {variant === 'compact' ? '없음' : '오늘의 감정 · 없음'}
      </span>
    )
  }
  const display = resolveEmotionDisplay(authorTodayEmotion)
  return (
    <span className="author-today-emotion" aria-label={`오늘의 감정 ${display.name}`}>
      {variant === 'compact' ? (
        <>
          {display.emoji} {display.name}
        </>
      ) : (
        <>오늘의 감정 · {display.emoji} {display.name}</>
      )}
    </span>
  )
}