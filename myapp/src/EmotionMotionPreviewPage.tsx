import { useState } from 'react'
import EmotionAnimatedResultCard from './EmotionAnimatedResultCard.tsx'
import { FINE_GRAINED_KO_LABELS, resolveEmotionDisplay } from './emotionCatalog.ts'
import './emotion-motion.css'

const LABELS = [...FINE_GRAINED_KO_LABELS].sort((a, b) => a.localeCompare(b, 'ko'))

export default function EmotionMotionPreviewPage() {
  const [selected, setSelected] = useState<string>(LABELS[0] ?? '기쁨')
  const [playToken, setPlayToken] = useState(1)

  function selectEmotion(ko: string) {
    if (ko === selected) {
      setPlayToken((t) => t + 1)
    } else {
      setSelected(ko)
      setPlayToken((t) => t + 1)
    }
  }

  const display = resolveEmotionDisplay(selected)

  return (
    <main className="app-main-inner emotion-motion-preview-page">
      <h1 className="page-title">감정 Motion 프리뷰 (28)</h1>
      <p className="status-muted composer-hint">
        실제 저장 화면과 동일한 <code>EmotionAnimatedResultCard</code>입니다. 같은 감정을 다시 누르면 모션이
        재생됩니다.
      </p>
      <div className="card">
        <p className="composer-hint status-muted">
          선택: <strong>{display.name}</strong> ({display.motion})
        </p>
        <div className="emotion-motion-preview__buttons" role="list">
          {LABELS.map((ko) => (
            <button
              key={ko}
              type="button"
              role="listitem"
              className={`btn btn-secondary btn--compact${
                selected === ko ? ' emotion-motion-preview__btn--active' : ''
              }`}
              onClick={() => selectEmotion(ko)}
            >
              {resolveEmotionDisplay(ko).emoji} {ko}
            </button>
          ))}
        </div>
        <div className="emotion-motion-preview__stage">
          <EmotionAnimatedResultCard emotionStored={selected} playToken={playToken} />
        </div>
      </div>
    </main>
  )
}