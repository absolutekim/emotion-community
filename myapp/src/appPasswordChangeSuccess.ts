import { discardAllAuthComposeDrafts } from './authComposerDraftStore.ts'
import {
  markAuthSessionEnded,
  notifyPasswordChangedExternally,
} from './authSessionController.ts'

export const PASSWORD_CHANGED_TOAST_MESSAGE =
  '비밀번호가 변경되었습니다. 다시 로그인해 주세요.'

export function applyPasswordChangeSuccessActions(options: {
  clearDiary: () => void
  setAuthUser: () => void
  navigateHome: () => void
  showPasswordChangedToast: () => void
}): void {
  discardAllAuthComposeDrafts()
  options.clearDiary()
  markAuthSessionEnded()
  options.setAuthUser()
  notifyPasswordChangedExternally()
  options.navigateHome()
  options.showPasswordChangedToast()
}