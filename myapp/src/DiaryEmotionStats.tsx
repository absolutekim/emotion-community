import { useMemo } from 'react'
import type { DiaryResponse } from './api/diaries.ts'
import EmotionStaticDisplay from './EmotionStaticDisplay.tsx'
import './emotion-motion.css'

type Props = {
  diaries: DiaryResponse[]
}

export default function DiaryEmotionStats({ diaries }: Props) {
  const counts = useMemo(() => {
    const map = new Map<string, number>()
    for (const entry of diaries) {
      const key = entry.emotion.trim()
      map.set(key, (map.get(key) ?? 0) + 1)
    }
    return [...map.entries()].sort((a, b) => b[1] - a[1])
  }, [diaries])

  if (diaries.length === 0) {
    return null
  }

  return (
    <section className="card emotion-stats" aria-labelledby="emotion-stats-title">
      <h2 id="emotion-stats-title" className="section-title">
        감정 통계 (목록 기준)
      </h2>
      <p className="status-muted composer-hint">
        저장한 일기를 바탕으로 감정별 기록 횟수를 보여드려요.
      </p>
      <MotionLessStats counts={counts} />
    </section>
  )
}

function MotionLessStats({ counts }: { counts: [string, number][] }) {
  return (
    <div className="emotion-stats__grid">
      {counts.map(([emotion, count]) => (
        <span key={emotion} className="emotion-stats__item">
          <EmotionStaticDisplay emotionStored={emotion} />
          <span className="status-muted">×{count}</span>
        </span>
      ))}
    </div>
  )
}