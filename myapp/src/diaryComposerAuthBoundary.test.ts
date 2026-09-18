import { describe, expect, it } from 'vitest'
import {
  shouldDropStaleAnalyzeResult,
  shouldResetComposerOnUserSwitch,
} from './diaryComposerAuthBoundary.ts'

describe('shouldResetComposerOnUserSwitch', () => {
  it('resets when switching between two logged-in users', () => {
    expect(shouldResetComposerOnUserSwitch(1, 2)).toBe(true)
  })

  it('does not reset on guest to login or logout', () => {
    expect(shouldResetComposerOnUserSwitch(null, 2)).toBe(false)
    expect(shouldResetComposerOnUserSwitch(1, null)).toBe(false)
  })

  it('does not reset on same-user identity refresh', () => {
    expect(shouldResetComposerOnUserSwitch(5, 5)).toBe(false)
  })
})

describe('shouldDropStaleAnalyzeResult', () => {
  it('drops when account changed during in-flight analyze (A draft must not land on B)', () => {
    expect(shouldDropStaleAnalyzeResult(0, 0, 1, 2)).toBe(true)
  })

  it('drops when content revision changed', () => {
    expect(shouldDropStaleAnalyzeResult(0, 1, 1, 1)).toBe(true)
  })

  it('keeps when same user and same revision (normal re-render safe path)', () => {
    expect(shouldDropStaleAnalyzeResult(3, 3, 7, 7)).toBe(false)
  })
})