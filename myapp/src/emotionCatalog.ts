export type EmotionMotionProfile =
  | 'bounceJoy'
  | 'surprisePop'
  | 'annoyanceShake'
  | 'angerShake'
  | 'sadDrop'
  | 'sadSink'
  | 'neutralSettle'
  | 'fearTremble'
  | 'disgustRecoil'
  | 'nodPop'
  | 'heartPulse'
  | 'wobble'
  | 'leanPeek'
  | 'driftPulse'
  | 'headShake'
  | 'blushPop'
  | 'sparkleRise'
  | 'gentleRise'
  | 'puffUp'
  | 'lightPop'
  | 'exhaleSettle'

export const EMOTION_MOTION_PROFILES: EmotionMotionProfile[] = [
  'bounceJoy',
  'surprisePop',
  'annoyanceShake',
  'angerShake',
  'sadDrop',
  'sadSink',
  'neutralSettle',
  'fearTremble',
  'disgustRecoil',
  'nodPop',
  'heartPulse',
  'wobble',
  'leanPeek',
  'driftPulse',
  'headShake',
  'blushPop',
  'sparkleRise',
  'gentleRise',
  'puffUp',
  'lightPop',
  'exhaleSettle',
]

export type EmotionDisplay = {
  name: string
  emoji: string
  motion: EmotionMotionProfile
}

/** GoEmotions 28 Korean labels — keep in sync with ai/emotion_labels.json */
const FINE_GRAINED: Record<string, EmotionDisplay> = {
  감탄: { name: '감탄', emoji: '✨', motion: 'sparkleRise' },
  재미: { name: '재미', emoji: '😄', motion: 'bounceJoy' },
  분노: { name: '분노', emoji: '😠', motion: 'angerShake' },
  짜증: { name: '짜증', emoji: '😒', motion: 'annoyanceShake' },
  동의: { name: '동의', emoji: '👍', motion: 'nodPop' },
  배려: { name: '배려', emoji: '🫶', motion: 'heartPulse' },
  혼란: { name: '혼란', emoji: '😕', motion: 'wobble' },
  호기심: { name: '호기심', emoji: '🧐', motion: 'leanPeek' },
  갈망: { name: '갈망', emoji: '💫', motion: 'driftPulse' },
  실망: { name: '실망', emoji: '😞', motion: 'sadSink' },
  반대: { name: '반대', emoji: '👎', motion: 'headShake' },
  혐오: { name: '혐오', emoji: '🤢', motion: 'disgustRecoil' },
  당황: { name: '당황', emoji: '😳', motion: 'blushPop' },
  신남: { name: '신남', emoji: '🤩', motion: 'bounceJoy' },
  두려움: { name: '두려움', emoji: '😨', motion: 'fearTremble' },
  감사: { name: '감사', emoji: '🙏', motion: 'gentleRise' },
  비탄: { name: '비탄', emoji: '💔', motion: 'sadSink' },
  기쁨: { name: '기쁨', emoji: '😄', motion: 'bounceJoy' },
  사랑: { name: '사랑', emoji: '🥰', motion: 'heartPulse' },
  긴장: { name: '긴장', emoji: '😰', motion: 'fearTremble' },
  낙관: { name: '낙관', emoji: '🙂', motion: 'gentleRise' },
  자부심: { name: '자부심', emoji: '😌', motion: 'puffUp' },
  깨달음: { name: '깨달음', emoji: '💡', motion: 'lightPop' },
  안도: { name: '안도', emoji: '😮‍💨', motion: 'exhaleSettle' },
  죄책감: { name: '죄책감', emoji: '😔', motion: 'sadSink' },
  슬픔: { name: '슬픔', emoji: '😢', motion: 'sadDrop' },
  놀람: { name: '놀람', emoji: '😲', motion: 'surprisePop' },
  중립: { name: '중립', emoji: '😐', motion: 'neutralSettle' },
}

export const FINE_GRAINED_KO_LABELS = Object.keys(FINE_GRAINED)

const LEGACY_7: Record<string, EmotionDisplay> = {
  공포: { name: '공포', emoji: '😨', motion: 'fearTremble' },
  놀람: { name: '놀람', emoji: '😲', motion: 'surprisePop' },
  분노: { name: '분노', emoji: '😠', motion: 'angerShake' },
  슬픔: { name: '슬픔', emoji: '😢', motion: 'sadDrop' },
  중립: { name: '중립', emoji: '😐', motion: 'neutralSettle' },
  행복: { name: '행복', emoji: '😄', motion: 'bounceJoy' },
  혐오: { name: '혐오', emoji: '🤢', motion: 'disgustRecoil' },
}

/** Stored DB emotion string → display (legacy 7 + 28 fine labels). */
export function resolveEmotionDisplay(stored: string): EmotionDisplay {
  const trimmed = stored.trim()
  if (FINE_GRAINED[trimmed]) {
    return FINE_GRAINED[trimmed]
  }
  if (LEGACY_7[trimmed]) {
    return LEGACY_7[trimmed]
  }
  return { name: trimmed, emoji: '💭', motion: 'neutralSettle' }
}

export function formatEmotionLabel(stored: string): string {
  const { emoji, name } = resolveEmotionDisplay(stored)
  return `${emoji} ${name}`
}