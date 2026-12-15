import { describe, expect, it } from 'vitest'
import {
  hasCommunityPostComposeAttachment,
  isCommunityPostComposeDirty,
  isDiaryComposeDirty,
  isTextDirty,
} from './unsavedComposeDirty.ts'

describe('unsavedComposeDirty', () => {
  it('treats whitespace-only text as not dirty for new compose', () => {
    expect(isDiaryComposeDirty('   \n')).toBe(false)
    expect(isCommunityPostComposeDirty('  ', '\t', false)).toBe(false)
  })

  it('detects meaningful new input and attachment changes', () => {
    expect(isDiaryComposeDirty('오늘')).toBe(true)
    expect(isCommunityPostComposeDirty('', '', true)).toBe(true)
    expect(
      hasCommunityPostComposeAttachment(null, 'blob:preview', null),
    ).toBe(true)
  })

  it('compares edit text with trim', () => {
    expect(isTextDirty(' hello ', 'hello')).toBe(false)
    expect(isTextDirty('hello', 'world')).toBe(true)
    expect(isTextDirty('   ', '')).toBe(false)
  })
})