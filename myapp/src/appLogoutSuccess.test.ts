import { describe, expect, it, vi } from 'vitest'
import { applyLogoutSuccessActions, LOGOUT_TOAST_MESSAGE } from './appLogoutSuccess.ts'

describe('applyLogoutSuccessActions', () => {
  it('clears diary, auth, navigates home, and shows toast', () => {
    const clearDiary = vi.fn()
    const setAuthUser = vi.fn()
    const navigateHome = vi.fn()
    const showLogoutToast = vi.fn()

    applyLogoutSuccessActions({
      clearDiary,
      setAuthUser,
      navigateHome,
      showLogoutToast,
    })

    expect(clearDiary).toHaveBeenCalledTimes(1)
    expect(setAuthUser).toHaveBeenCalledWith(null)
    expect(navigateHome).toHaveBeenCalledTimes(1)
    expect(showLogoutToast).toHaveBeenCalledTimes(1)
    expect(LOGOUT_TOAST_MESSAGE).toBe('로그아웃되었습니다.')
  })
})