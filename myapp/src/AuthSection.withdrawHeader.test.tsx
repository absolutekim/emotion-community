import React from 'react'
import { cleanup, render, screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { MemoryRouter } from 'react-router-dom'
import AuthSection from './AuthSection.tsx'
import type { UserResponse } from './api/auth.ts'
import {
  markAuthSessionEstablished,
  notifyAccountWithdrawnExternally,
} from './authSessionController.ts'

const authUser: UserResponse = {
  id: 42,
  loginId: 'wd_header',
  nickname: 'PW검증',
  todayEmotionPublic: false,
}

describe('AuthSection after account withdrawal', () => {
  beforeEach(() => {
    markAuthSessionEstablished()
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo) => {
        const url = typeof input === 'string' ? input : input.url
        if (url.includes('/api/auth/me')) {
          return new Response(JSON.stringify(authUser), {
            status: 200,
            headers: { 'Content-Type': 'application/json' },
          })
        }
        return new Response(null, { status: 404 })
      }),
    )
  })

  afterEach(() => {
    cleanup()
    vi.unstubAllGlobals()
  })

  it('shows guest header when parent clears authUser after withdraw notify', async () => {
    const onAuthChange = vi.fn()
    const { rerender } = render(
      <MemoryRouter>
        <AuthSection
          authUser={authUser}
          onLogoutSuccess={vi.fn()}
          onAuthChange={onAuthChange}
        />
      </MemoryRouter>,
    )

    await waitFor(() => {
      expect(screen.getByRole('button', { name: '로그아웃' })).toBeInTheDocument()
    })
    expect(screen.getByText('PW검증')).toBeInTheDocument()

    rerender(
      <MemoryRouter>
        <AuthSection
          authUser={null}
          onLogoutSuccess={vi.fn()}
          onAuthChange={onAuthChange}
        />
      </MemoryRouter>,
    )
    notifyAccountWithdrawnExternally()

    const header = document.querySelector('.app-header__auth-inner')
    expect(header).not.toBeNull()
    await waitFor(() => {
      expect(header!.querySelector('.auth-user')).toBeNull()
      expect(
        within(header as HTMLElement).getByRole('button', { name: '로그인' }),
      ).toBeInTheDocument()
    })
    expect(within(header as HTMLElement).queryByRole('button', { name: '로그아웃' })).toBeNull()
  })
})