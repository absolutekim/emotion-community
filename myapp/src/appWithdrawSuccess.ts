import { discardAllAuthComposeDrafts } from './authComposerDraftStore.ts'
import { clearAuthReturnTo } from './authReturnNavigation.ts'
import {
  markAuthSessionEnded,
  notifyAccountWithdrawnExternally,
} from './authSessionController.ts'

export const WITHDRAW_SUCCESS_TOAST_MESSAGE = '회원 탈퇴가 완료되었습니다.'

export function applyWithdrawSuccessActions(options: {
  clearDiary: () => void
  setAuthUser: () => void
  navigateHome: () => void
  showWithdrawSuccessToast: () => void
}): void {
  discardAllAuthComposeDrafts()
  clearAuthReturnTo()
  options.clearDiary()
  markAuthSessionEnded()
  options.setAuthUser()
  notifyAccountWithdrawnExternally()
  options.navigateHome()
  options.showWithdrawSuccessToast()
}