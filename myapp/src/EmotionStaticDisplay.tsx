import { resolveEmotionDisplay } from './emotionCatalog.ts'
import './emotion-motion.css'

type Props = {
  emotionStored: string
  className?: string
}

/** Calendar, list, stats — no Motion animation. */
export default function EmotionStaticDisplay({ emotionStored, className = '' }: Props) {
  const display = resolveEmotionDisplay(emotionStored)
  return (
    <span className={`emotion-display-static${className ? ` ${className}` : ''}`}>
      <span className="emotion-display-static__emoji" aria-hidden="true">
        {display.emoji}
      </span>
      <span>{display.name}</span>
    </span>
  )
}