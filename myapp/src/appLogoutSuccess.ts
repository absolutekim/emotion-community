import { discardAllAuthComposeDrafts } from './authComposerDraftStore.ts'
import { clearAuthReturnTo } from './authReturnNavigation.ts'
import { markAuthSessionEnded, notifyAuthSessionChangedExternally } from './authSessionController.ts'
import { LOGOUT_TOAST_MESSAGE } from './AppToast.tsx'

/** Side effects run after a confirmed successful server logout. */
export function applyLogoutSuccessActions(actions: {
  clearDiary: () => void
  setAuthUser: (user: null) => void
  navigateHome: () => void
  showLogoutToast: () => void
}) {
  discardAllAuthComposeDrafts()
  clearAuthReturnTo()
  markAuthSessionEnded()
  actions.clearDiary()
  actions.setAuthUser(null)
  actions.navigateHome()
  actions.showLogoutToast()
  notifyAuthSessionChangedExternally()
}

export { LOGOUT_TOAST_MESSAGE }