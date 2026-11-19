import { readFileSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { describe, expect, it } from 'vitest'
import {
  EMOTION_MOTION_PROFILES,
  FINE_GRAINED_KO_LABELS,
  resolveEmotionDisplay,
  type EmotionMotionProfile,
} from './emotionCatalog.ts'

const __dir = dirname(fileURLToPath(import.meta.url))
const labelsJson = JSON.parse(
  readFileSync(resolve(__dir, '../../ai/emotion_labels.json'), 'utf-8'),
) as { labels: { ko: string }[] }

const jsonKos = labelsJson.labels.map((row) => row.ko)

describe('emotionCatalog motion mapping', () => {
  it('covers all 28 GoEmotions Korean labels with a known motion profile', () => {
    expect(FINE_GRAINED_KO_LABELS).toHaveLength(28)
    expect(jsonKos).toHaveLength(28)
    expect([...FINE_GRAINED_KO_LABELS].sort()).toEqual([...jsonKos].sort())

    for (const ko of jsonKos) {
      const display = resolveEmotionDisplay(ko)
      expect(EMOTION_MOTION_PROFILES as readonly EmotionMotionProfile[]).toContain(display.motion)
      expect(display.emoji.length).toBeGreaterThan(0)
    }
  })
})