import React from 'react'
import { render, screen, act } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import AppToast, { LOGOUT_TOAST_DURATION_MS, LOGOUT_TOAST_MESSAGE } from './AppToast.tsx'

describe('AppToast', () => {
  beforeEach(() => {
    vi.useFakeTimers()
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('shows message and auto-dismisses after duration', () => {
    const onClose = vi.fn()
    render(<AppToast message={LOGOUT_TOAST_MESSAGE} onClose={onClose} />)

    expect(screen.getByRole('status')).toHaveTextContent(LOGOUT_TOAST_MESSAGE)

    act(() => {
      vi.advanceTimersByTime(LOGOUT_TOAST_DURATION_MS - 1)
    })
    expect(onClose).not.toHaveBeenCalled()

    act(() => {
      vi.advanceTimersByTime(1)
    })
    expect(onClose).toHaveBeenCalledTimes(1)
  })
})