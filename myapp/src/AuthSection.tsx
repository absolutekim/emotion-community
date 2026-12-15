import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  clearAuthReturnTo,
  consumeAuthReturnTo,
  OPEN_LOGIN_EVENT,
} from './authReturnNavigation.ts'
import {
  discardAuthComposeDraftsForOtherUser,
} from './authComposerDraftStore.ts'
import {
  bumpAuthSessionEpoch,
  getAuthSessionEpoch,
  markAuthSessionEnded,
  markAuthSessionEstablished,
  notifyAuthSessionChangedExternally,
  reportProtectedApiUnauthorized,
  SESSION_EXPIRED_LOGIN_NOTICE,
  shouldTreatMeAsSessionExpiry,
  subscribeAuthSessionController,
} from './authSessionController.ts'
import {
  fetchMe,
  login,
  logout,
  signup,
  type UserResponse,
} from './api/auth.ts'
import { validateLogin, validateSignup } from './authValidation.ts'
import { useRequestLeave } from './useUnsavedComposeGuard.ts'

type AuthSessionState =
  | { kind: 'loading' }
  | { kind: 'authenticated'; user: UserResponse }
  | { kind: 'unauthenticated' }
  | { kind: 'server_error' }

type AuthFormView = 'none' | 'login' | 'signup'

export type AuthSessionKind = AuthSessionState['kind']

type AuthSectionProps = {
  authUser: UserResponse | null
  onLogoutSuccess: () => void
  onAuthChange: (user: UserResponse | null) => void
  onAuthReadyChange?: (ready: boolean) => void
  onSessionKindChange?: (kind: AuthSessionKind) => void
  onRegisterRetry?: (retry: () => void) => void
}

function headerUserLabel(user: UserResponse): string {
  const trimmed = user.nickname?.trim()
  return trimmed ? trimmed : user.loginId
}

export default function AuthSection({
  authUser,
  onLogoutSuccess,
  onAuthChange,
  onAuthReadyChange,
  onSessionKindChange,
  onRegisterRetry,
}: AuthSectionProps) {
  const navigate = useNavigate()
  const requestLeave = useRequestLeave()
  const [session, setSession] = useState<AuthSessionState>({ kind: 'loading' })
  const [formView, setFormView] = useState<AuthFormView>('none')
  const refreshInFlightRef = useRef(false)
  const sessionKindRef = useRef(session.kind)
  const authUserRef = useRef(authUser)
  sessionKindRef.current = session.kind
  authUserRef.current = authUser

  const [loginId, setLoginId] = useState('')
  const [nickname, setNickname] = useState('')
  const [password, setPassword] = useState('')
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const [formError, setFormError] = useState<string | null>(null)
  const [formNotice, setFormNotice] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)
  const [logoutSubmitting, setLogoutSubmitting] = useState(false)

  const refreshSession = useCallback(
    async (options: { initial: boolean; fromBroadcast?: boolean }) => {
      if (refreshInFlightRef.current) {
        return
      }
      refreshInFlightRef.current = true
      const epochAtStart = getAuthSessionEpoch()

      const wasAuthenticated =
        sessionKindRef.current === 'authenticated' || authUserRef.current !== null

      if (options.initial) {
        setSession({ kind: 'loading' })
      }

      const result = await fetchMe()
      refreshInFlightRef.current = false

      if (epochAtStart !== getAuthSessionEpoch()) {
        return
      }

      if (result.status === 'authenticated') {
        markAuthSessionEstablished()
        discardAuthComposeDraftsForOtherUser(result.user.id)
        setSession({ kind: 'authenticated', user: result.user })
        return
      }

      if (result.status === 'unauthenticated') {
        if (options.initial) {
          setSession({ kind: 'unauthenticated' })
          return
        }
        if (options.fromBroadcast) {
          markAuthSessionEnded()
          setSession({ kind: 'unauthenticated' })
          return
        }
        if (shouldTreatMeAsSessionExpiry(wasAuthenticated, false)) {
          reportProtectedApiUnauthorized()
          setSession({ kind: 'unauthenticated' })
          setFormView('login')
          setFormNotice(SESSION_EXPIRED_LOGIN_NOTICE)
          return
        }
        markAuthSessionEnded()
        setSession({ kind: 'unauthenticated' })
        return
      }

      setSession({ kind: 'server_error' })
    },
    [],
  )

  useEffect(() => {
    void refreshSession({ initial: true })
  }, [refreshSession])

  useEffect(() => {
    const onOpenLogin = () => openLogin()
    window.addEventListener(OPEN_LOGIN_EVENT, onOpenLogin)
    return () => window.removeEventListener(OPEN_LOGIN_EVENT, onOpenLogin)
  }, [])

  useEffect(() => {
    return subscribeAuthSessionController({
      onSessionExpired: () => {
        setSession({ kind: 'unauthenticated' })
        setFormView('login')
        setFormNotice(SESSION_EXPIRED_LOGIN_NOTICE)
        setFormError(null)
        setPassword('')
      },
      onAuthSyncSilent: () => {
        void refreshSession({ initial: false, fromBroadcast: true })
      },
      onPasswordChangedRemotely: () => {
        setSession({ kind: 'unauthenticated' })
        setFormView('login')
        setFormNotice(null)
        setFormError(null)
        setPassword('')
        onAuthChange(null)
      },
      onAccountWithdrawnRemotely: () => {
        setSession({ kind: 'unauthenticated' })
        setFormView('login')
        setFormNotice(null)
        setFormError(null)
        setPassword('')
        onAuthChange(null)
      },
    })
  }, [refreshSession, onAuthChange])

  useEffect(() => {
    onSessionKindChange?.(session.kind)
  }, [session.kind, onSessionKindChange])

  useEffect(() => {
    onRegisterRetry?.(() => {
      void refreshSession({ initial: false })
    })
  }, [refreshSession, onRegisterRetry])

  useEffect(() => {
    if (session.kind === 'loading') {
      onAuthReadyChange?.(false)
      return
    }
    onAuthReadyChange?.(true)
    if (session.kind === 'authenticated') {
      onAuthChange(session.user)
      return
    }
    onAuthChange(null)
  }, [session, onAuthChange, onAuthReadyChange])

  useEffect(() => {
    if (authUser === null) {
      setSession((prev) => {
        if (prev.kind === 'authenticated') {
          return { kind: 'unauthenticated' }
        }
        return prev
      })
      return
    }
    setSession((prev) => {
      if (prev.kind !== 'authenticated' || prev.user.id !== authUser.id) {
        return prev
      }
      if (
        prev.user.nickname === authUser.nickname &&
        prev.user.loginId === authUser.loginId
      ) {
        return prev
      }
      return { kind: 'authenticated', user: authUser }
    })
  }, [authUser])

  function openLogin() {
    setFormView('login')
    setFormError(null)
    setFormNotice(null)
    setFieldErrors({})
    setPassword('')
  }

  function openSignup() {
    setFormView('signup')
    setFormError(null)
    setFormNotice(null)
    setFieldErrors({})
    setLoginId('')
    setNickname('')
    setPassword('')
  }

  function closeForm() {
    setFormView('none')
    setFormError(null)
    setFormNotice(null)
    setFieldErrors({})
    setNickname('')
    setPassword('')
    clearAuthReturnTo()
  }

  async function handleSignupSubmit(event: FormEvent) {
    event.preventDefault()
    if (submitting) return

    const errors = validateSignup(loginId, password, nickname)
    if (errors.loginId || errors.password || errors.nickname) {
      setFieldErrors({
        ...(errors.loginId ? { loginId: errors.loginId } : {}),
        ...(errors.password ? { password: errors.password } : {}),
        ...(errors.nickname ? { nickname: errors.nickname } : {}),
      })
      setFormError(null)
      return
    }

    setSubmitting(true)
    setFieldErrors({})
    setFormError(null)
    setFormNotice(null)

    const id = loginId.trim()
    const result = await signup(id, password, nickname.trim())
    setSubmitting(false)

    if (result.ok) {
      setLoginId(id)
      setPassword('')
      setFormView('login')
      setFormNotice('가입이 완료되었습니다. 로그인해 주세요.')
      return
    }

    if (result.status === 409) {
      setFormError(result.message ?? '이미 사용 중인 아이디입니다.')
      return
    }
    setFormError(result.message ?? '회원가입에 실패했습니다.')
  }

  async function handleLoginSubmit(event: FormEvent) {
    event.preventDefault()
    if (submitting) return

    const errors = validateLogin(loginId, password)
    if (errors.loginId || errors.password) {
      setFieldErrors({
        ...(errors.loginId ? { loginId: errors.loginId } : {}),
        ...(errors.password ? { password: errors.password } : {}),
      })
      setFormError(null)
      return
    }

    setSubmitting(true)
    setFieldErrors({})
    setFormError(null)
    setFormNotice(null)

    const result = await login(loginId.trim(), password)
    setSubmitting(false)

    if (result.ok) {
      markAuthSessionEstablished()
      discardAuthComposeDraftsForOtherUser(result.data.id)
      bumpAuthSessionEpoch()
      setSession({ kind: 'authenticated', user: result.data })
      setFormView('none')
      setPassword('')
      setFormError(null)
      setFormNotice(null)
      notifyAuthSessionChangedExternally()
      const returnTo = consumeAuthReturnTo()
      if (returnTo) {
        navigate(returnTo)
      }
      return
    }

    if (result.status === 401) {
      setFormError('아이디 또는 비밀번호가 올바르지 않습니다.')
      return
    }
    setFormError(result.message ?? '로그인에 실패했습니다.')
  }

  async function performLogoutRequest() {
    if (logoutSubmitting) return
    setLogoutSubmitting(true)
    const result = await logout()
    setLogoutSubmitting(false)

    if (result.ok) {
      setSession({ kind: 'unauthenticated' })
      setFormView('none')
      setLoginId('')
      setPassword('')
      setFormError(null)
      setFormNotice(null)
      onLogoutSuccess()
      return
    }
    setFormError(result.message ?? '로그아웃에 실패했습니다.')
  }

  function handleLogout() {
    requestLeave(() => {
      void performLogoutRequest()
    })
  }

  if (session.kind === 'loading') {
    return <span className="status-muted" aria-busy="true">계정 확인 중…</span>
  }

  const showGuestAuth =
    session.kind === 'unauthenticated' || session.kind === 'server_error'

  return (
    <>
      <div className="app-header__auth-inner">
        {session.kind === 'authenticated' ? (
          <>
            <span>
              <span className="status-muted">로그인 </span>
              <span className="auth-user auth-user--id" title={session.user.loginId}>
                {headerUserLabel(session.user)}
              </span>
            </span>
            <button
              type="button"
              className="btn btn-ghost"
              onClick={handleLogout}
              disabled={logoutSubmitting}
            >
              {logoutSubmitting ? '로그아웃 중…' : '로그아웃'}
            </button>
          </>
        ) : (
          <>
            <button type="button" className="btn btn-ghost" onClick={openLogin}>
              로그인
            </button>
            <button type="button" className="btn btn-ghost" onClick={openSignup}>
              회원가입
            </button>
          </>
        )}

        {formError && session.kind === 'authenticated' && (
          <p className="alert alert--error" role="alert">
            {formError}
          </p>
        )}
      </div>

      {formView === 'login' && showGuestAuth && (
        <form className="auth-panel" onSubmit={(e) => void handleLoginSubmit(e)}>
          <h2 className="auth-panel__title">로그인</h2>
          {formNotice && (
            <p className="status-muted" role="status">
              {formNotice}
            </p>
          )}
          <label className="field-label" htmlFor="auth-login-id">
            아이디
          </label>
          <input
            id="auth-login-id"
            className="field"
            type="text"
            autoComplete="username"
            maxLength={64}
            value={loginId}
            onChange={(e) => setLoginId(e.target.value)}
            disabled={submitting}
          />
          {fieldErrors.loginId && (
            <p className="alert alert--error" role="alert">
              {fieldErrors.loginId}
            </p>
          )}
          <label className="field-label" htmlFor="auth-login-password">
            비밀번호
          </label>
          <input
            id="auth-login-password"
            className="field"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            disabled={submitting}
          />
          {fieldErrors.password && (
            <p className="alert alert--error" role="alert">
              {fieldErrors.password}
            </p>
          )}
          {formError && (
            <p className="alert alert--error" role="alert">
              {formError}
            </p>
          )}
          <FormActionButtons submitting={submitting} onCancel={closeForm} submitLabel="로그인" />
        </form>
      )}

      {formView === 'signup' && showGuestAuth && (
        <form className="auth-panel" onSubmit={(e) => void handleSignupSubmit(e)}>
          <h2 className="auth-panel__title">회원가입</h2>
          <label className="field-label" htmlFor="auth-signup-id">
            아이디 (1–64자)
          </label>
          <input
            id="auth-signup-id"
            className="field"
            type="text"
            autoComplete="username"
            maxLength={64}
            value={loginId}
            onChange={(e) => setLoginId(e.target.value)}
            disabled={submitting}
          />
          {fieldErrors.loginId && (
            <p className="alert alert--error" role="alert">
              {fieldErrors.loginId}
            </p>
          )}
          <label className="field-label" htmlFor="auth-signup-password">
            비밀번호 (8–72자)
          </label>
          <input
            id="auth-signup-password"
            className="field"
            type="password"
            autoComplete="new-password"
            maxLength={72}
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            disabled={submitting}
          />
          {fieldErrors.password && (
            <p className="alert alert--error" role="alert">
              {fieldErrors.password}
            </p>
          )}
          <label className="field-label" htmlFor="auth-signup-nickname">
            닉네임 (2–20자)
          </label>
          <input
            id="auth-signup-nickname"
            className="field"
            type="text"
            autoComplete="nickname"
            maxLength={20}
            value={nickname}
            onChange={(e) => setNickname(e.target.value)}
            disabled={submitting}
          />
          {fieldErrors.nickname && (
            <p className="alert alert--error" role="alert">
              {fieldErrors.nickname}
            </p>
          )}
          {formError && (
            <p className="alert alert--error" role="alert">
              {formError}
            </p>
          )}
          <FormActionButtons submitting={submitting} onCancel={closeForm} submitLabel="가입하기" />
        </form>
      )}
    </>
  )
}

function FormActionButtons({
  submitting,
  onCancel,
  submitLabel,
}: {
  submitting: boolean
  onCancel: () => void
  submitLabel: string
}) {
  return (
    <div className="btn-row">
      <button type="submit" className="btn btn-primary" disabled={submitting}>
        {submitting ? '처리 중…' : submitLabel}
      </button>
      <button type="button" className="btn btn-secondary" onClick={onCancel} disabled={submitting}>
        닫기
      </button>
    </div>
  )
}