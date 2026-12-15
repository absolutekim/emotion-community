import { describe, expect, it, vi } from 'vitest'
import { applyPasswordChangeSuccessActions, PASSWORD_CHANGED_TOAST_MESSAGE } from './appPasswordChangeSuccess.ts'
import { stashDiaryComposeDraft, takeDiaryComposeDraftForUser } from './authComposerDraftStore.ts'

describe('applyPasswordChangeSuccessActions', () => {
  it('discards drafts instead of stashing on password change', () => {
    stashDiaryComposeDraft(1, 'should not restore')
    const clearDiary = vi.fn()
    const setAuthUser = vi.fn()
    const navigateHome = vi.fn()
    const showToast = vi.fn()
    applyPasswordChangeSuccessActions({
      clearDiary,
      setAuthUser,
      navigateHome,
      showPasswordChangedToast: showToast,
    })
    expect(clearDiary).toHaveBeenCalled()
    expect(setAuthUser).toHaveBeenCalled()
    expect(navigateHome).toHaveBeenCalled()
    expect(showToast).toHaveBeenCalled()
    expect(takeDiaryComposeDraftForUser(1)).toBeNull()
    expect(PASSWORD_CHANGED_TOAST_MESSAGE).toContain('다시 로그인')
  })
})