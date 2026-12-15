import React from 'react'
import { render, screen, cleanup } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { createMemoryRouter, RouterProvider } from 'react-router-dom'
import { UnsavedLeaveProvider, useUnsavedLeave } from './UnsavedLeaveProvider.tsx'
// useUnsavedLeave is only valid under provider in these tests
import { useUnsavedComposeGuard } from './useUnsavedComposeGuard.ts'

function TestRouter({ children }: { children: React.ReactNode }) {
  const router = createMemoryRouter(
    [
      {
        path: '/',
        element: <UnsavedLeaveProvider>{children}</UnsavedLeaveProvider>,
      },
      { path: '/other', element: <p>other page</p> },
    ],
    { initialEntries: ['/'] },
  )
  return <RouterProvider router={router} />
}

function Probe({ dirty, onDiscard }: { dirty: boolean; onDiscard: () => void }) {
  const { requestLeave } = useUnsavedLeave()
  useUnsavedComposeGuard('probe', dirty, onDiscard)
  return (
    <button type="button" onClick={() => requestLeave(() => {})}>
      leave
    </button>
  )
}

describe('UnsavedLeaveProvider', () => {
  afterEach(() => {
    cleanup()
  })

  it('shows confirm and stays on 계속 작성하기', async () => {
    const user = userEvent.setup()
    const discard = vi.fn()

    render(
      <TestRouter>
        <Probe dirty onDiscard={discard} />
      </TestRouter>,
    )

    await user.click(screen.getByRole('button', { name: 'leave' }))
    expect(screen.getByText(/저장하지 않은 내용이 사라집니다/)).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: '계속 작성하기' }))
    expect(discard).not.toHaveBeenCalled()
  })

  it('discards and runs pending action on 나가기', async () => {
    const user = userEvent.setup()
    const discard = vi.fn()
    const action = vi.fn()

    function LeaveButton() {
      const { requestLeave } = useUnsavedLeave()
      useUnsavedComposeGuard('probe', true, discard)
      return (
        <button type="button" onClick={() => requestLeave(action)}>
          leave
        </button>
      )
    }

    render(
      <TestRouter>
        <LeaveButton />
      </TestRouter>,
    )

    await user.click(screen.getByRole('button', { name: 'leave' }))
    await user.click(screen.getByRole('button', { name: '나가기' }))
    expect(discard).toHaveBeenCalledTimes(1)
    expect(action).toHaveBeenCalledTimes(1)
  })
})