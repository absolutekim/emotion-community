export type EmotionMotionVariant = 'happy' | 'surprise' | 'sad' | 'none'

export type EmotionDisplay = {
  name: string
  emoji: string
  motion: EmotionMotionVariant
}

const FINE_GRAINED: Record<string, EmotionDisplay> = {
  감탄: { name: '감탄', emoji: '✨', motion: 'happy' },
  재미: { name: '재미', emoji: '😄', motion: 'happy' },
  분노: { name: '분노', emoji: '😠', motion: 'none' },
  짜증: { name: '짜증', emoji: '😒', motion: 'none' },
  동의: { name: '동의', emoji: '👍', motion: 'none' },
  배려: { name: '배려', emoji: '🫶', motion: 'happy' },
  혼란: { name: '혼란', emoji: '😕', motion: 'none' },
  호기심: { name: '호기심', emoji: '🧐', motion: 'none' },
  갈망: { name: '갈망', emoji: '💫', motion: 'none' },
  실망: { name: '실망', emoji: '😞', motion: 'sad' },
  반대: { name: '반대', emoji: '👎', motion: 'none' },
  혐오: { name: '혐오', emoji: '🤢', motion: 'none' },
  당황: { name: '당황', emoji: '😳', motion: 'none' },
  신남: { name: '신남', emoji: '🤩', motion: 'happy' },
  두려움: { name: '두려움', emoji: '😨', motion: 'none' },
  감사: { name: '감사', emoji: '🙏', motion: 'happy' },
  비탄: { name: '비탄', emoji: '💔', motion: 'sad' },
  기쁨: { name: '기쁨', emoji: '😄', motion: 'happy' },
  사랑: { name: '사랑', emoji: '🥰', motion: 'happy' },
  긴장: { name: '긴장', emoji: '😰', motion: 'none' },
  낙관: { name: '낙관', emoji: '🙂', motion: 'happy' },
  자부심: { name: '자부심', emoji: '😌', motion: 'happy' },
  깨달음: { name: '깨달음', emoji: '💡', motion: 'none' },
  안도: { name: '안도', emoji: '😮‍💨', motion: 'none' },
  죄책감: { name: '죄책감', emoji: '😔', motion: 'sad' },
  슬픔: { name: '슬픔', emoji: '😢', motion: 'sad' },
  놀람: { name: '놀람', emoji: '😲', motion: 'surprise' },
  중립: { name: '중립', emoji: '😐', motion: 'none' },
}

const LEGACY_7: Record<string, EmotionDisplay> = {
  공포: { name: '공포', emoji: '😨', motion: 'none' },
  놀람: { name: '놀람', emoji: '😲', motion: 'surprise' },
  분노: { name: '분노', emoji: '😠', motion: 'none' },
  슬픔: { name: '슬픔', emoji: '😢', motion: 'sad' },
  중립: { name: '중립', emoji: '😐', motion: 'none' },
  행복: { name: '행복', emoji: '😄', motion: 'happy' },
  혐오: { name: '혐오', emoji: '🤢', motion: 'none' },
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
  return { name: trimmed, emoji: '💭', motion: 'none' }
}

export function formatEmotionLabel(stored: string): string {
  const { emoji, name } = resolveEmotionDisplay(stored)
  return `${emoji} ${name}`
}