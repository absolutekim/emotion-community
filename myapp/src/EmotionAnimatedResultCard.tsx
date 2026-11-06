import { motion, useReducedMotion } from 'motion/react'
import { resolveEmotionDisplay, type EmotionMotionVariant } from './emotionCatalog.ts'
import './emotion-motion.css'

type Props = {
  emotionStored: string
  playToken: number
}

function AnimatedEmoji({
  playToken,
  emoji,
  motionVariant,
}: {
  playToken: number
  emoji: string
  motionVariant: EmotionMotionVariant
}) {
  const key = `${motionVariant}-${playToken}`

  if (motionVariant === 'happy') {
    return (
      <>
        <motion.span
          key={key}
          className="emotion-motion-card__emoji"
          aria-hidden="true"
          initial={{ scale: 0.4, opacity: 0.6 }}
          animate={{ scale: [0.4, 1.5, 0.92, 1.06, 1], opacity: 1 }}
          transition={{ duration: 0.72, times: [0, 0.42, 0.62, 0.82, 1] }}
        >
          {emoji}
        </motion.span>
        <motion.span
          key={`sparkle-l-${playToken}`}
          className="emotion-motion-card__sparkle emotion-motion-card__sparkle--left"
          aria-hidden="true"
          initial={{ opacity: 0, scale: 0.6 }}
          animate={{ opacity: [0, 1, 0], scale: [0.6, 1.1, 0.8] }}
          transition={{ duration: 0.45, delay: 0.22 }}
        >
          ✨
        </motion.span>
        <motion.span
          key={`sparkle-r-${playToken}`}
          className="emotion-motion-card__sparkle emotion-motion-card__sparkle--right"
          aria-hidden="true"
          initial={{ opacity: 0, scale: 0.6 }}
          animate={{ opacity: [0, 1, 0], scale: [0.6, 1.1, 0.8] }}
          transition={{ duration: 0.45, delay: 0.26 }}
        >
          ✨
        </motion.span>
      </>
    )
  }

  if (motionVariant === 'surprise') {
    return (
      <motion.span
        key={key}
        className="emotion-motion-card__emoji"
        aria-hidden="true"
        initial={{ scale: 0.55, x: 0 }}
        animate={{
          scale: [0.55, 1.22, 1],
          x: [0, 0, -9, 9, -5, 5, 0],
        }}
        transition={{
          duration: 0.68,
          times: [0, 0.28, 0.38, 0.52, 0.66, 0.8, 1],
        }}
      >
        {emoji}
      </motion.span>
    )
  }

  if (motionVariant === 'sad') {
    return (
      <motion.span
        key={key}
        className="emotion-motion-card__emoji"
        aria-hidden="true"
        initial={{ y: -12, opacity: 0 }}
        animate={{ y: 0, opacity: 1 }}
        transition={{ duration: 0.62, ease: [0.22, 1, 0.36, 1] }}
      >
        {emoji}
      </motion.span>
    )
  }

  return (
    <motion.span
      key={key}
      className="emotion-motion-card__emoji"
      aria-hidden="true"
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      transition={{ duration: 0.4 }}
    >
      {emoji}
    </motion.span>
  )
}

export default function EmotionAnimatedResultCard({ emotionStored, playToken }: Props) {
  const reduceMotion = useReducedMotion()
  const display = resolveEmotionDisplay(emotionStored)

  return (
    <div
      className="emotion-motion-card emotion-result emotion-result--preview"
      role="status"
      aria-live="polite"
      data-motion-play-token={playToken}
    >
      <span className="emotion-result__label">대표 감정</span>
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
        <AnimatedEmoji
          playToken={playToken}
          emoji={display.emoji}
          motionVariant={display.motion}
        />
      )}
      <span className="emotion-result__value">
        {display.emoji} {display.name}
      </span>
    </div>
  )
}