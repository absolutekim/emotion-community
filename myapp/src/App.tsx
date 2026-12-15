import { lazy, Suspense, useCallback, useEffect, useRef, useState } from 'react'
import {
  BrowserRouter,
  Link,
  NavLink,
  Route,
  Routes,
  useLocation,
  useNavigate,
} from 'react-router-dom'
import AppToast, { LOGOUT_TOAST_MESSAGE } from './AppToast.tsx'
import { applyLogoutSuccessActions } from './appLogoutSuccess.ts'
import {
  applyPasswordChangeSuccessActions,
  PASSWORD_CHANGED_TOAST_MESSAGE,
} from './appPasswordChangeSuccess.ts'
import { applyWithdrawSuccessActions, WITHDRAW_SUCCESS_TOAST_MESSAGE } from './appWithdrawSuccess.ts'
import { discardAllAuthComposeDrafts } from './authComposerDraftStore.ts'
import AuthSection, { type AuthSessionKind } from './AuthSection.tsx'
import CommunityPage from './CommunityPage.tsx'
import CommunityPostDetailPage from './CommunityPostDetailPage.tsx'
import CommunityPostComposePage from './CommunityPostComposePage.tsx'
import DiaryPage from './DiaryPage.tsx'
import HomePage from './HomePage.tsx'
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

const EmotionMotionPreviewPage = lazy(() => import('./EmotionMotionPreviewPage.tsx'))

export default function App() {
  return (
    <BrowserRouter>
      <AppShell />
    </BrowserRouter>
  )
}

function AppShell() {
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
    applyLogoutSuccessActions({
      clearDiary: () => clearDiaryRef.current?.(),
      setAuthUser: () => setAuthUser(null),
      navigateHome: () => navigate('/', { replace: true }),
      showLogoutToast: () => setAppToastMessage(LOGOUT_TOAST_MESSAGE),
    })
  }, [navigate])

  const handlePasswordChangeSuccess = useCallback(() => {
    applyPasswordChangeSuccessActions({
      clearDiary: () => clearDiaryRef.current?.(),
      setAuthUser: () => setAuthUser(null),
      navigateHome: () => navigate('/', { replace: true }),
      showPasswordChangedToast: () => setAppToastMessage(PASSWORD_CHANGED_TOAST_MESSAGE),
    })
  }, [navigate])

  const handlePasswordChangedRemotely = useCallback(() => {
    discardAllAuthComposeDrafts()
    clearDiaryRef.current?.()
    setAuthUser(null)
    authRetryRef.current()
  }, [])

  const handleWithdrawSuccess = useCallback(() => {
    applyWithdrawSuccessActions({
      clearDiary: () => clearDiaryRef.current?.(),
      setAuthUser: () => setAuthUser(null),
      navigateHome: () => navigate('/', { replace: true }),
      showWithdrawSuccessToast: () => setAppToastMessage(WITHDRAW_SUCCESS_TOAST_MESSAGE),
    })
  }, [navigate])

  const handleAccountWithdrawnRemotely = useCallback(() => {
    discardAllAuthComposeDrafts()
    clearDiaryRef.current?.()
    setAuthUser(null)
    authRetryRef.current()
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
        stashDiaryDraftRef.current?.()
        clearDiaryRef.current?.()
        setAuthUser(null)
        setAppToastMessage(SESSION_EXPIRED_TOAST_MESSAGE)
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
    <div className="app-shell" data-theme={theme}>
      {appToastMessage ? (
        <AppToast message={appToastMessage} onClose={() => setAppToastMessage(null)} />
      ) : null}
      <header className="app-header">
        <div className="app-header__inner">
          <div className="app-header__row">
            <div className="app-header__top">
              <Link to="/" className="app-header__brand">
                <BrandMark />
                <span className="app-header__brand-text">Emotion Community</span>
              </Link>
              <div className="app-header__top-actions">
                <ThemeToggle theme={theme} onToggle={handleThemeToggle} />
                <div className="app-header__auth-block">
                  <AuthSection
                    authUser={authUser}
                    onLogoutSuccess={handleLogoutSuccess}
                    onAuthChange={handleAuthChange}
                    onAuthReadyChange={setAuthReady}
                    onSessionKindChange={setAuthSessionKind}
                    onRegisterRetry={(retry) => {
                      authRetryRef.current = retry
                    }}
                  />
                </div>
              </div>
            </div>
            <nav className="app-tabs" aria-label="주요 메뉴">
              <NavLink
                to="/"
                end
                className={({ isActive }) => `app-tab${isActive ? ' app-tab--active' : ''}`}
              >
                홈
              </NavLink>
              <NavLink
                to="/mypage"
                className={({ isActive }) => `app-tab${isActive ? ' app-tab--active' : ''}`}
              >
                마이페이지
              </NavLink>
              <NavLink
                to="/community"
                className={({ isActive }) => `app-tab${isActive ? ' app-tab--active' : ''}`}
              >
                커뮤니티
              </NavLink>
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
        <Routes>
          <Route path="/" element={<HomePage />} />
          <Route
            path="/mypage"
            element={
              <DiaryPage
                authUser={authUser}
                onAuthUserChange={handleAuthChange}
                onProtectedAuthLost={handleProtectedAuthLost}
                onPasswordChangeSuccess={handlePasswordChangeSuccess}
                onWithdrawSuccess={handleWithdrawSuccess}
                registerClear={(fn) => {
                  clearDiaryRef.current = fn
                }}
                registerStashDraft={(fn) => {
                  stashDiaryDraftRef.current = fn
                }}
              />
            }
          />
          <Route path="/community" element={<CommunityPage authUser={authUser} />} />
          <Route
            path="/community/posts/new"
            element={
              <CommunityPostComposePage
                authUser={authUser}
                authReady={authReady}
                onProtectedAuthLost={handleProtectedAuthLost}
              />
            }
          />
          <Route
            path="/community/posts/:postId"
            element={
              <CommunityPostDetailPage
                authUser={authUser}
                onProtectedAuthLost={handleProtectedAuthLost}
              />
            }
          />
          {import.meta.env.DEV ? (
            <Route
              path="/dev/emotion-motion-preview"
              element={
                <Suspense fallback={null}>
                  <EmotionMotionPreviewPage />
                </Suspense>
              }
            />
          ) : null}
        </Routes>
      </div>
    </div>
  )
}