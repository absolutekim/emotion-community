import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Outlet, useLocation, useNavigate } from 'react-router-dom'
import GuardedLink from './GuardedLink.tsx'
import GuardedNavLink from './GuardedNavLink.tsx'
import { UnsavedLeaveProvider } from './UnsavedLeaveProvider.tsx'
import { withUnsavedLeaveBypass } from './unsavedLeaveBypass.ts'
import AppToast, { LOGOUT_TOAST_MESSAGE } from './AppToast.tsx'
import { applyLogoutSuccessActions } from './appLogoutSuccess.ts'
import {
  applyPasswordChangeSuccessActions,
  PASSWORD_CHANGED_TOAST_MESSAGE,
} from './appPasswordChangeSuccess.ts'
import { applyWithdrawSuccessActions, WITHDRAW_SUCCESS_TOAST_MESSAGE } from './appWithdrawSuccess.ts'
import { discardAllAuthComposeDrafts } from './authComposerDraftStore.ts'
import { AppShellProvider, type AppShellContextValue } from './appShellContext.tsx'
import AuthSection, { type AuthSessionKind } from './AuthSection.tsx'
import ThemeToggle from './ThemeToggle.tsx'
import type { UserResponse } from './api/auth.ts'
import { clearAuthReturnToUnlessMatchesPath } from './authReturnNavigation.ts'
import {
  initAuthSessionBroadcast,
  SESSION_EXPIRED_TOAST_MESSAGE,
  subscribeAuthSessionController,
} from './authSessionController.ts'
import { handleProtectedApiUnauthorized } from './authProtectedApi.ts'
import {
  oppositeTheme,
  persistTheme,
  readStoredTheme,
  resolveTheme,
  type ThemeMode,
} from './themePreference.ts'
import './app-layout.css'
import './brand-home.css'
import BrandMark from './BrandMark.tsx'

export default function AppShell() {
  const navigate = useNavigate()
  const location = useLocation()
  const [authUser, setAuthUser] = useState<UserResponse | null>(null)
  const [authReady, setAuthReady] = useState(false)
  const clearDiaryRef = useRef<(() => void) | null>(null)
  const stashDiaryDraftRef = useRef<(() => void) | null>(null)
  const [theme, setTheme] = useState<ThemeMode>(() => resolveTheme())
  const [authSessionKind, setAuthSessionKind] = useState<AuthSessionKind>('loading')
  const authRetryRef = useRef<() => void>(() => {})
  const [appToastMessage, setAppToastMessage] = useState<string | null>(null)

  const handleAuthChange = useCallback((user: UserResponse | null) => {
    setAuthUser(user)
  }, [])

  const handleLogoutSuccess = useCallback(() => {
    withUnsavedLeaveBypass(() => {
      applyLogoutSuccessActions({
        clearDiary: () => clearDiaryRef.current?.(),
        setAuthUser: () => setAuthUser(null),
        navigateHome: () => navigate('/', { replace: true }),
        showLogoutToast: () => setAppToastMessage(LOGOUT_TOAST_MESSAGE),
      })
    })
  }, [navigate])

  const handlePasswordChangeSuccess = useCallback(() => {
    withUnsavedLeaveBypass(() => {
      applyPasswordChangeSuccessActions({
        clearDiary: () => clearDiaryRef.current?.(),
        setAuthUser: () => setAuthUser(null),
        navigateHome: () => navigate('/', { replace: true }),
        showPasswordChangedToast: () => setAppToastMessage(PASSWORD_CHANGED_TOAST_MESSAGE),
      })
    })
  }, [navigate])

  const handlePasswordChangedRemotely = useCallback(() => {
    withUnsavedLeaveBypass(() => {
      discardAllAuthComposeDrafts()
      clearDiaryRef.current?.()
      setAuthUser(null)
      authRetryRef.current()
    })
  }, [])

  const handleWithdrawSuccess = useCallback(() => {
    withUnsavedLeaveBypass(() => {
      applyWithdrawSuccessActions({
        clearDiary: () => clearDiaryRef.current?.(),
        setAuthUser: () => setAuthUser(null),
        navigateHome: () => navigate('/', { replace: true }),
        showWithdrawSuccessToast: () => setAppToastMessage(WITHDRAW_SUCCESS_TOAST_MESSAGE),
      })
    })
  }, [navigate])

  const handleAccountWithdrawnRemotely = useCallback(() => {
    withUnsavedLeaveBypass(() => {
      discardAllAuthComposeDrafts()
      clearDiaryRef.current?.()
      setAuthUser(null)
      authRetryRef.current()
    })
  }, [])

  const handleProtectedAuthLost = useCallback(() => {
    handleProtectedApiUnauthorized(401)
  }, [])

  const handleThemeToggle = useCallback(() => {
    setTheme((current) => {
      const next = oppositeTheme(current)
      persistTheme(next)
      return next
    })
  }, [])

  const registerClearDiary = useCallback((fn: () => void) => {
    clearDiaryRef.current = fn
  }, [])

  const registerStashDiaryDraft = useCallback((fn: () => void) => {
    stashDiaryDraftRef.current = fn
  }, [])

  const registerAuthRetry = useCallback((fn: () => void) => {
    authRetryRef.current = fn
  }, [])

  const showAppToast = useCallback((message: string) => {
    setAppToastMessage(message)
  }, [])

  const shellContext = useMemo<AppShellContextValue>(
    () => ({
      authUser,
      authReady,
      authSessionKind,
      onAuthChange: handleAuthChange,
      onLogoutSuccess: handleLogoutSuccess,
      onProtectedAuthLost: handleProtectedAuthLost,
      onPasswordChangeSuccess: handlePasswordChangeSuccess,
      onWithdrawSuccess: handleWithdrawSuccess,
      registerClearDiary,
      registerStashDiaryDraft,
      registerAuthRetry,
      showAppToast,
    }),
    [
      authUser,
      authReady,
      authSessionKind,
      handleAuthChange,
      handleLogoutSuccess,
      handleProtectedAuthLost,
      handlePasswordChangeSuccess,
      handleWithdrawSuccess,
      registerClearDiary,
      registerStashDiaryDraft,
      registerAuthRetry,
      showAppToast,
    ],
  )

  useEffect(() => {
    document.documentElement.dataset.ecTheme = theme
  }, [theme])

  useEffect(() => {
    if (readStoredTheme() !== null) {
      return
    }
    const mq = window.matchMedia('(prefers-color-scheme: dark)')
    const onChange = () => {
      setTheme(mq.matches ? 'night' : 'day')
    }
    mq.addEventListener('change', onChange)
    return () => mq.removeEventListener('change', onChange)
  }, [])

  useEffect(() => {
    clearAuthReturnToUnlessMatchesPath(location.pathname)
  }, [location.pathname])

  const prevAuthUserRef = useRef<UserResponse | null>(null)
  useEffect(() => {
    if (prevAuthUserRef.current !== null && authUser === null) {
      clearDiaryRef.current?.()
    }
    prevAuthUserRef.current = authUser
  }, [authUser])

  useEffect(() => {
    return subscribeAuthSessionController({
      onSessionExpired: () => {
        withUnsavedLeaveBypass(() => {
          stashDiaryDraftRef.current?.()
          clearDiaryRef.current?.()
          setAuthUser(null)
          setAppToastMessage(SESSION_EXPIRED_TOAST_MESSAGE)
        })
      },
      onAuthSyncSilent: () => {
        authRetryRef.current()
      },
      onPasswordChangedRemotely: () => {
        handlePasswordChangedRemotely()
      },
      onAccountWithdrawnRemotely: () => {
        handleAccountWithdrawnRemotely()
      },
    })
  }, [handlePasswordChangedRemotely, handleAccountWithdrawnRemotely])

  useEffect(() => {
    const requestSilentRefresh = () => {
      authRetryRef.current()
    }

    const disposeBroadcast = initAuthSessionBroadcast()

    const onVisibility = () => {
      if (document.visibilityState === 'visible') {
        requestSilentRefresh()
      }
    }
    const onPageShow = (event: PageTransitionEvent) => {
      if (event.persisted) {
        requestSilentRefresh()
      }
    }

    document.addEventListener('visibilitychange', onVisibility)
    window.addEventListener('pageshow', onPageShow)
    return () => {
      disposeBroadcast()
      document.removeEventListener('visibilitychange', onVisibility)
      window.removeEventListener('pageshow', onPageShow)
    }
  }, [])

  return (
    <UnsavedLeaveProvider>
      <AppShellProvider value={shellContext}>
        <div className="app-shell" data-theme={theme}>
          {appToastMessage ? (
            <AppToast message={appToastMessage} onClose={() => setAppToastMessage(null)} />
          ) : null}
          <header className="app-header">
            <div className="app-header__inner">
              <div className="app-header__row">
                <div className="app-header__top">
                  <GuardedLink to="/" className="app-header__brand">
                    <BrandMark />
                    <span className="app-header__brand-text">Emotion Community</span>
                  </GuardedLink>
                  <div className="app-header__top-actions">
                    <ThemeToggle theme={theme} onToggle={handleThemeToggle} />
                    <div className="app-header__auth-block">
                      <AuthSection
                        authUser={authUser}
                        onLogoutSuccess={handleLogoutSuccess}
                        onAuthChange={handleAuthChange}
                        onAuthReadyChange={setAuthReady}
                        onSessionKindChange={setAuthSessionKind}
                        onRegisterRetry={registerAuthRetry}
                      />
                    </div>
                  </div>
                </div>
                <nav className="app-tabs" aria-label="주요 메뉴">
                  <GuardedNavLink
                    to="/"
                    end
                    className={({ isActive }) => `app-tab${isActive ? ' app-tab--active' : ''}`}
                  >
                    홈
                  </GuardedNavLink>
                  <GuardedNavLink
                    to="/mypage"
                    className={({ isActive }) => `app-tab${isActive ? ' app-tab--active' : ''}`}
                  >
                    마이페이지
                  </GuardedNavLink>
                  <GuardedNavLink
                    to="/community"
                    className={({ isActive }) => `app-tab${isActive ? ' app-tab--active' : ''}`}
                  >
                    커뮤니티
                  </GuardedNavLink>
                </nav>
              </div>
            </div>
            {authSessionKind === 'server_error' && (
              <div className="app-header__connectivity-banner" role="status">
                <p className="app-header__connectivity-message">인증 서버에 연결할 수 없습니다.</p>
                <button
                  type="button"
                  className="btn btn-ghost btn--compact"
                  onClick={() => authRetryRef.current()}
                >
                  다시 시도
                </button>
              </div>
            )}
          </header>
          <div className="app-main">
            <Outlet />
          </div>
        </div>
      </AppShellProvider>
    </UnsavedLeaveProvider>
  )
}