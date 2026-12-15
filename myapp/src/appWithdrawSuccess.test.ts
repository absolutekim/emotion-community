import { describe, expect, it, vi } from 'vitest'
import { applyWithdrawSuccessActions, WITHDRAW_SUCCESS_TOAST_MESSAGE } from './appWithdrawSuccess.ts'
import { stashDiaryComposeDraft, takeDiaryComposeDraftForUser } from './authComposerDraftStore.ts'

describe('applyWithdrawSuccessActions', () => {
  it('discards drafts and clears session markers', () => {
    stashDiaryComposeDraft(1, 'should not restore')
    const clearDiary = vi.fn()
    const setAuthUser = vi.fn()
    const navigateHome = vi.fn()
    const showToast = vi.fn()
    applyWithdrawSuccessActions({
      clearDiary,
      setAuthUser,
      navigateHome,
      showWithdrawSuccessToast: showToast,
    })
    expect(clearDiary).toHaveBeenCalled()
    expect(setAuthUser).toHaveBeenCalled()
    expect(navigateHome).toHaveBeenCalled()
    expect(showToast).toHaveBeenCalled()
    expect(takeDiaryComposeDraftForUser(1)).toBeNull()
    expect(WITHDRAW_SUCCESS_TOAST_MESSAGE).toContain('탈퇴')
  })
})