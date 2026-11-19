import { motion } from 'motion/react'
import type { EmotionMotionProfile } from './emotionCatalog.ts'

type Props = {
  playToken: number
  emoji: string
  profile: EmotionMotionProfile
}

export default function EmotionMotionAnimatedEmoji({ playToken, emoji, profile }: Props) {
  const key = `${profile}-${playToken}`
  const className = 'emotion-motion-card__emoji'

  switch (profile) {
    case 'bounceJoy':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          initial={{ y: 0, scale: 0.85, opacity: 0.7 }}
          animate={{ y: [0, -22, 0, -12, 0], scale: 1, opacity: 1 }}
          transition={{ duration: 0.75, times: [0, 0.32, 0.5, 0.72, 1], ease: 'easeOut' }}
        >
          {emoji}
        </motion.span>
      )
    case 'surprisePop':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          initial={{ scale: 0.55, opacity: 0.8 }}
          animate={{ scale: [0.55, 1.28, 1], opacity: 1 }}
          transition={{ duration: 0.45, times: [0, 0.45, 1], ease: [0.22, 1.2, 0.36, 1] }}
        >
          {emoji}
        </motion.span>
      )
    case 'annoyanceShake':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          initial={{ x: 0, opacity: 0.85 }}
          animate={{
            x: [0, -11, 11, -9, 9, 0, -8, 8, 0],
            opacity: 1,
          }}
          transition={{ duration: 0.62, times: [0, 0.12, 0.24, 0.36, 0.48, 0.58, 0.7, 0.84, 1] }}
        >
          {emoji}
        </motion.span>
      )
    case 'angerShake':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          initial={{ x: 0, scale: 0.92 }}
          animate={{ x: [0, -14, 14, -10, 10, 0], scale: 1 }}
          transition={{ duration: 0.55, ease: 'easeInOut' }}
        >
          {emoji}
        </motion.span>
      )
    case 'sadDrop':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          initial={{ y: -16, opacity: 0 }}
          animate={{ y: 0, opacity: 1 }}
          transition={{ duration: 0.55, ease: [0.22, 1, 0.36, 1] }}
        >
          {emoji}
        </motion.span>
      )
    case 'sadSink':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          initial={{ y: -8, scale: 0.92, opacity: 0.6 }}
          animate={{ y: [ -8, 4, 0 ], scale: 1, opacity: 1 }}
          transition={{ duration: 0.6, times: [0, 0.55, 1] }}
        >
          {emoji}
        </motion.span>
      )
    case 'neutralSettle':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          initial={{ scale: 0.82, opacity: 0.75 }}
          animate={{ scale: [0.82, 1.08, 1], opacity: 1 }}
          transition={{ duration: 0.55, times: [0, 0.55, 1], ease: 'easeOut' }}
        >
          {emoji}
        </motion.span>
      )
    case 'fearTremble':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          animate={{ x: [0, -4, 4, -3, 3, 0], opacity: 1 }}
          transition={{ duration: 0.5, repeat: 1, repeatType: 'mirror' }}
        >
          {emoji}
        </motion.span>
      )
    case 'disgustRecoil':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          initial={{ scale: 1, rotate: 0 }}
          animate={{ scale: [1, 0.88, 1.02, 1], rotate: [0, -6, 6, 0] }}
          transition={{ duration: 0.55 }}
        >
          {emoji}
        </motion.span>
      )
    case 'nodPop':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          animate={{ y: [0, 6, -4, 0], scale: [1, 1.08, 1] }}
          transition={{ duration: 0.45 }}
        >
          {emoji}
        </motion.span>
      )
    case 'heartPulse':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          animate={{ scale: [0.9, 1.15, 1, 1.08, 1] }}
          transition={{ duration: 0.65, times: [0, 0.25, 0.45, 0.7, 1] }}
        >
          {emoji}
        </motion.span>
      )
    case 'wobble':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          animate={{ rotate: [0, -8, 8, -5, 5, 0] }}
          transition={{ duration: 0.55 }}
        >
          {emoji}
        </motion.span>
      )
    case 'leanPeek':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          animate={{ x: [0, 8, 0], rotate: [0, 6, 0] }}
          transition={{ duration: 0.5 }}
        >
          {emoji}
        </motion.span>
      )
    case 'driftPulse':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          animate={{ scale: [0.85, 1.12, 1], opacity: [0.7, 1, 1] }}
          transition={{ duration: 0.55 }}
        >
          {emoji}
        </motion.span>
      )
    case 'headShake':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          animate={{ rotate: [0, -12, 12, -8, 0] }}
          transition={{ duration: 0.5 }}
        >
          {emoji}
        </motion.span>
      )
    case 'blushPop':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          animate={{ scale: [0.8, 1.18, 1] }}
          transition={{ duration: 0.42 }}
        >
          {emoji}
        </motion.span>
      )
    case 'sparkleRise':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          initial={{ y: 8, scale: 0.7, opacity: 0.6 }}
          animate={{ y: 0, scale: [0.7, 1.2, 1], opacity: 1 }}
          transition={{ duration: 0.6 }}
        >
          {emoji}
        </motion.span>
      )
    case 'gentleRise':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          initial={{ y: 6, opacity: 0.75 }}
          animate={{ y: 0, opacity: 1 }}
          transition={{ duration: 0.48 }}
        >
          {emoji}
        </motion.span>
      )
    case 'puffUp':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          animate={{ scale: [0.88, 1.14, 1] }}
          transition={{ duration: 0.5, ease: 'easeOut' }}
        >
          {emoji}
        </motion.span>
      )
    case 'lightPop':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          animate={{ scale: [0.6, 1.22, 1], opacity: [0.5, 1, 1] }}
          transition={{ duration: 0.48 }}
        >
          {emoji}
        </motion.span>
      )
    case 'exhaleSettle':
      return (
        <motion.span
          key={key}
          className={className}
          aria-hidden="true"
          animate={{ scale: [1.12, 0.94, 1], y: [0, 2, 0] }}
          transition={{ duration: 0.55 }}
        >
          {emoji}
        </motion.span>
      )
  }
}