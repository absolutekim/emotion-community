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
      className="emotion-motion-card emotion-result emotion-result--stacked emotion-result--saved"
      role="status"
      aria-live="polite"
      data-emotion={emotionStored}
      data-motion-play-token={playToken}
      data-motion-profile={display.motion}
    >
      <p className="emotion-result__saved-lead">대표 감정</p>
      <p className="emotion-motion-card__name emotion-motion-card__name--hero">{display.name}</p>
      <div className="emotion-motion-card__stage emotion-motion-card__stage--compact">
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
    </div>
  )
}