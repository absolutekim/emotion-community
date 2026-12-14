import React from 'react'
import { describe, expect, it } from 'vitest'
import { render, screen } from '@testing-library/react'
import { AuthorTodayEmotionLine } from './authorTodayEmotionDisplay.tsx'

describe('AuthorTodayEmotionLine', () => {
  it('hides the row when authorTodayEmotion is null or undefined', () => {
    const { container: c1, unmount: u1 } = render(<AuthorTodayEmotionLine authorTodayEmotion={null} />)
    expect(c1.querySelector('.author-today-emotion')).toBeNull()
    u1()
    const { container: c2 } = render(<AuthorTodayEmotionLine />)
    expect(c2.querySelector('.author-today-emotion')).toBeNull()
  })

  it('shows 없음 when public but empty string', () => {
    render(<AuthorTodayEmotionLine authorTodayEmotion="" />)
    expect(screen.getByText(/오늘의 감정 · 없음/)).toBeTruthy()
  })

  it('shows emoji and label for a known emotion', () => {
    render(<AuthorTodayEmotionLine authorTodayEmotion="슬픔" />)
    expect(screen.getByText(/오늘의 감정 · .*슬픔/)).toBeTruthy()
  })

  it('compact variant omits the leading label', () => {
    const { container } = render(<AuthorTodayEmotionLine authorTodayEmotion="행복" variant="compact" />)
    expect(container.textContent ?? '').not.toMatch(/오늘의 감정 ·/)
    expect(screen.getByLabelText(/오늘의 감정 행복/)).toBeTruthy()
  })
})