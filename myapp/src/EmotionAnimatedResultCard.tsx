import { motion, useReducedMotion } from 'motion/react'
import { resolveEmotionDisplay } from './emotionCatalog.ts'
import EmotionMotionAnimatedEmoji from './emotionMotionAnimatedEmoji.tsx'
import './emotion-motion.css'

type Props = {
  emotionStored: string
  playToken: number
}

export default function EmotionAnimatedResultCard({ emotionStored, playToken }: Props) {
  const reduceMotion = useReducedMotion()
  const display = resolveEmotionDisplay(emotionStored)

  return (
    <div
      className="emotion-motion-card emotion-result emotion-result--stacked"
      role="status"
      aria-live="polite"
      data-motion-play-token={playToken}
      data-motion-profile={display.motion}
    >
      <p className="emotion-result__label">대표 감정</p>
      <div className="emotion-motion-card__stage">
        {reduceMotion ? (
          <motion.span
            key={playToken}
            className="emotion-motion-card__emoji"
            aria-hidden="true"
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            transition={{ duration: 0.35 }}
          >
            {display.emoji}
          </motion.span>
        ) : (
          <EmotionMotionAnimatedEmoji
            playToken={playToken}
            emoji={display.emoji}
            profile={display.motion}
          />
        )}
      </div>
      <p className="emotion-motion-card__name">{display.name}</p>
    </div>
  )
}