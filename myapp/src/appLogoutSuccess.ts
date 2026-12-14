import { LOGOUT_TOAST_MESSAGE } from './AppToast.tsx'

/** Side effects run after a confirmed successful server logout. */
export function applyLogoutSuccessActions(actions: {
  clearDiary: () => void
  setAuthUser: (user: null) => void
  navigateHome: () => void
  showLogoutToast: () => void
}) {
  actions.clearDiary()
  actions.setAuthUser(null)
  actions.navigateHome()
  actions.showLogoutToast()
}

export { LOGOUT_TOAST_MESSAGE }