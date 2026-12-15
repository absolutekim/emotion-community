import React from 'react'
import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import AccountSettingsPanel from './AccountSettingsPanel.tsx'

const withdrawAccount = vi.fn()

vi.mock('./api/auth.ts', async (importOriginal) => {
  const actual = await importOriginal<typeof import('./api/auth.ts')>()
  return {
    ...actual,
    withdrawAccount: (...args: unknown[]) => withdrawAccount(...args),
    fetchMe: vi.fn(async () => ({ status: 'unauthenticated' as const })),
    changePassword: vi.fn(),
  }
})

describe('AccountSettingsPanel withdraw flow', () => {
  afterEach(() => {
    cleanup()
    vi.clearAllMocks()
  })

  beforeEach(() => {
    withdrawAccount.mockResolvedValue({ ok: true as const })
  })

  function renderOpen() {
    return render(
      <AccountSettingsPanel
        open
        onClose={vi.fn()}
        onPasswordChangeSuccess={vi.fn()}
        onWithdrawSuccess={vi.fn()}
        onProtectedAuthLost={vi.fn()}
      />,
    )
  }

  it('shows withdraw area and opens confirm step', async () => {
    const user = userEvent.setup()
    renderOpen()
    expect(screen.getByRole('heading', { name: '계정 설정' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: '회원 탈퇴' }))
    expect(screen.getByRole('heading', { name: '회원 탈퇴' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '회원 탈퇴', exact: true })).toBeDisabled()
  })

  it('enables submit when checkbox and password are set', async () => {
    const user = userEvent.setup()
    renderOpen()
    await user.click(screen.getByRole('button', { name: '회원 탈퇴' }))
    const submit = screen.getByRole('button', { name: '회원 탈퇴', exact: true })
    expect(submit).toBeDisabled()
    await user.click(screen.getByRole('checkbox'))
    expect(submit).toBeDisabled()
    await user.type(screen.getByLabelText('현재 비밀번호'), 'password12')
    expect(submit).toBeEnabled()
  })

  it('clears withdraw state on cancel', async () => {
    const user = userEvent.setup()
    renderOpen()
    await user.click(screen.getByRole('button', { name: '회원 탈퇴' }))
    await user.click(screen.getByRole('checkbox'))
    await user.type(screen.getByLabelText('현재 비밀번호'), 'password12')
    await user.click(screen.getByRole('button', { name: '취소' }))
    expect(screen.getByRole('heading', { name: '계정 설정' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: '회원 탈퇴' }))
    expect(screen.getByLabelText('현재 비밀번호')).toHaveValue('')
    expect(screen.getByRole('checkbox')).not.toBeChecked()
  })

  it('shows wrong password error and keeps flow', async () => {
    withdrawAccount.mockResolvedValueOnce({
      ok: false as const,
      status: 400,
      message: '현재 비밀번호가 올바르지 않습니다.',
    })
    const user = userEvent.setup()
    renderOpen()
    await user.click(screen.getByRole('button', { name: '회원 탈퇴' }))
    await user.click(screen.getByRole('checkbox'))
    await user.type(screen.getByLabelText('현재 비밀번호'), 'wrong')
    await user.click(screen.getByRole('button', { name: '회원 탈퇴', exact: true }))
    await waitFor(() => {
      expect(screen.getByRole('alert')).toHaveTextContent('현재 비밀번호가 올바르지 않습니다')
    })
  })

  it('calls onWithdrawSuccess after successful request', async () => {
    const onWithdrawSuccess = vi.fn()
    const onClose = vi.fn()
    render(
      <AccountSettingsPanel
        open
        onClose={onClose}
        onPasswordChangeSuccess={vi.fn()}
        onWithdrawSuccess={onWithdrawSuccess}
        onProtectedAuthLost={vi.fn()}
      />,
    )
    const user = userEvent.setup()
    await user.click(screen.getByRole('button', { name: '회원 탈퇴' }))
    await user.click(screen.getByRole('checkbox'))
    await user.type(screen.getByLabelText('현재 비밀번호'), 'password12')
    await user.click(screen.getByRole('button', { name: '회원 탈퇴', exact: true }))
    await waitFor(() => expect(withdrawAccount).toHaveBeenCalledWith('password12', true))
    await waitFor(() => expect(onWithdrawSuccess).toHaveBeenCalled())
    expect(onClose).toHaveBeenCalled()
  })
})