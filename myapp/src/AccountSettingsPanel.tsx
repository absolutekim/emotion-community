import { useEffect, useId, useRef, useState, type FormEvent } from 'react'
import { changePassword, withdrawAccount } from './api/auth.ts'
import PasswordField from './PasswordField.tsx'
import { handleProfileApiFailure } from './profileApiFailure.ts'
import { fetchMe } from './api/auth.ts'

type AccountSettingsPanelProps = {
  open: boolean
  onClose: () => void
  onPasswordChangeSuccess: () => void
  onWithdrawSuccess: () => void
  onProtectedAuthLost: () => void
}

type PanelView = 'settings' | 'withdraw'

function clearPasswordFields(
  setCurrent: (v: string) => void,
  setNew: (v: string) => void,
  setConfirm: (v: string) => void,
  setFormError: (v: string | null) => void,
) {
  setCurrent('')
  setNew('')
  setConfirm('')
  setFormError(null)
}

export default function AccountSettingsPanel({
  open,
  onClose,
  onPasswordChangeSuccess,
  onWithdrawSuccess,
  onProtectedAuthLost,
}: AccountSettingsPanelProps) {
  const dialogRef = useRef<HTMLDialogElement>(null)
  const withdrawConfirmId = useId()
  const [view, setView] = useState<PanelView>('settings')
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [formError, setFormError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)
  const [withdrawPassword, setWithdrawPassword] = useState('')
  const [withdrawAgreed, setWithdrawAgreed] = useState(false)
  const [withdrawError, setWithdrawError] = useState<string | null>(null)
  const [withdrawing, setWithdrawing] = useState(false)

  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog) return
    if (open && !dialog.open) {
      dialog.showModal()
    } else if (!open && dialog.open) {
      dialog.close()
    }
  }, [open])

  useEffect(() => {
    if (!open) {
      setView('settings')
      clearPasswordFields(setCurrentPassword, setNewPassword, setConfirmPassword, setFormError)
      setWithdrawPassword('')
      setWithdrawAgreed(false)
      setWithdrawError(null)
    }
  }, [open])

  function handleClose() {
    clearPasswordFields(setCurrentPassword, setNewPassword, setConfirmPassword, setFormError)
    setWithdrawPassword('')
    setWithdrawAgreed(false)
    setWithdrawError(null)
    setView('settings')
    onClose()
  }

  function handleCancelWithdraw() {
    setWithdrawPassword('')
    setWithdrawAgreed(false)
    setWithdrawError(null)
    setView('settings')
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (saving) return
    setFormError(null)
    setSaving(true)
    const result = await changePassword(currentPassword, newPassword, confirmPassword)
    setSaving(false)
    if (result.ok) {
      clearPasswordFields(setCurrentPassword, setNewPassword, setConfirmPassword, setFormError)
      onClose()
      onPasswordChangeSuccess()
      return
    }
    if (await handleProfileApiFailure(result, onProtectedAuthLost)) {
      clearPasswordFields(setCurrentPassword, setNewPassword, setConfirmPassword, setFormError)
      return
    }
    if (result.status === 429) {
      setFormError(result.message ?? '비밀번호 변경 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.')
      return
    }
    setFormError(result.message ?? '비밀번호 변경에 실패했습니다. 다시 시도해 주세요.')
  }

  async function handleWithdrawSubmit(event: FormEvent) {
    event.preventDefault()
    if (withdrawing || !withdrawAgreed || !withdrawPassword) return
    setWithdrawError(null)
    setWithdrawing(true)
    const result = await withdrawAccount(withdrawPassword, true)
    setWithdrawing(false)
    if (result.ok) {
      setWithdrawPassword('')
      setWithdrawAgreed(false)
      onClose()
      onWithdrawSuccess()
      return
    }
    if (result.status === 0) {
      const me = await fetchMe()
      if (me.status === 'unauthenticated') {
        onClose()
        onWithdrawSuccess()
        return
      }
      setWithdrawError('회원 탈퇴에 실패했습니다. 다시 시도해 주세요.')
      return
    }
    if (await handleProfileApiFailure(result, onProtectedAuthLost)) {
      setWithdrawPassword('')
      setWithdrawAgreed(false)
      return
    }
    if (result.status === 429) {
      setWithdrawError(result.message ?? '회원 탈퇴 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.')
      return
    }
    setWithdrawError(result.message ?? '회원 탈퇴에 실패했습니다. 다시 시도해 주세요.')
  }

  const withdrawReady = withdrawAgreed && withdrawPassword.length > 0 && !withdrawing

  return (
    <dialog
      ref={dialogRef}
      className="profile-edit-dialog account-settings-dialog"
      onClose={handleClose}
      onCancel={(event) => {
        event.preventDefault()
        handleClose()
      }}
    >
      <div className="profile-edit-dialog__inner">
        <header className="profile-edit-dialog__header">
          <h2 className="profile-edit-dialog__title">
            {view === 'settings' ? '계정 설정' : '회원 탈퇴'}
          </h2>
          <button type="button" className="btn btn-ghost btn--compact" onClick={handleClose}>
            닫기
          </button>
        </header>
        <div className="profile-edit-dialog__body account-settings account-settings--dialog">
          {view === 'settings' ? (
            <form className="account-settings__panel card card--password-change" onSubmit={handleSubmit}>
              <p className="status-muted account-settings__notice">
                비밀번호를 변경하면 현재 기기를 포함한 모든 기기에서 로그아웃됩니다.
              </p>
              <p className="status-muted account-settings__policy">
                8자 이상, 최대 72바이트까지 입력할 수 있습니다.
              </p>
              <PasswordField
                id="account-current-password"
                label="현재 비밀번호"
                value={currentPassword}
                onChange={setCurrentPassword}
                autoComplete="current-password"
                disabled={saving}
              />
              <PasswordField
                id="account-new-password"
                label="새 비밀번호"
                value={newPassword}
                onChange={setNewPassword}
                autoComplete="new-password"
                disabled={saving}
              />
              <PasswordField
                id="account-confirm-password"
                label="새 비밀번호 확인"
                value={confirmPassword}
                onChange={setConfirmPassword}
                autoComplete="new-password"
                disabled={saving}
                error={formError}
              />
              <div className="btn-row btn-row--start">
                <button type="submit" className="btn btn-primary" disabled={saving}>
                  {saving ? '변경 중…' : '비밀번호 변경'}
                </button>
              </div>
              <hr className="account-settings__divider" />
              <section className="account-settings__withdraw-intro" aria-labelledby="account-withdraw-heading">
                <h3 id="account-withdraw-heading" className="account-settings__withdraw-title">
                  회원 탈퇴
                </h3>
                <p className="status-muted account-settings__withdraw-desc">
                  계정과 개인 기록을 삭제합니다. 탈퇴 후에는 복구할 수 없습니다.
                </p>
                <button
                  type="button"
                  className="btn btn-danger btn--compact"
                  disabled={saving}
                  onClick={() => setView('withdraw')}
                >
                  회원 탈퇴
                </button>
              </section>
            </form>
          ) : (
            <form className="account-settings__panel card card--password-change" onSubmit={handleWithdrawSubmit}>
              <div className="account-settings__withdraw-copy">
                <p className="account-settings__withdraw-lead">회원 탈퇴 시 다음 정보가 삭제됩니다.</p>
                <ul className="account-settings__withdraw-list">
                  <li>작성한 일기 및 감정 기록</li>
                  <li>프로필 사진 및 배경 이미지</li>
                  <li>작성한 게시글 및 댓글 내용</li>
                  <li>계정 정보 및 개인 활동 기록</li>
                </ul>
                <p className="status-muted account-settings__withdraw-note">
                  다른 사용자의 댓글과 답글을 보존하기 위해 일부 게시글과 댓글의 자리는 삭제된 상태로 남을
                  수 있습니다. 탈퇴한 계정과 삭제된 데이터는 복구할 수 없습니다.
                </p>
              </div>
              <label className="account-settings__checkbox" htmlFor={withdrawConfirmId}>
                <input
                  id={withdrawConfirmId}
                  type="checkbox"
                  checked={withdrawAgreed}
                  onChange={(event) => setWithdrawAgreed(event.target.checked)}
                  disabled={withdrawing}
                />
                <span>위 내용을 확인했으며 회원 탈퇴에 동의합니다.</span>
              </label>
              <PasswordField
                id="account-withdraw-password"
                label="현재 비밀번호"
                value={withdrawPassword}
                onChange={setWithdrawPassword}
                autoComplete="current-password"
                disabled={withdrawing}
                error={withdrawError}
              />
              <div className="btn-row btn-row--start">
                <button
                  type="button"
                  className="btn btn-secondary"
                  disabled={withdrawing}
                  onClick={handleCancelWithdraw}
                >
                  취소
                </button>
                <button type="submit" className="btn btn-danger" disabled={!withdrawReady}>
                  {withdrawing ? '처리 중…' : '회원 탈퇴'}
                </button>
              </div>
            </form>
          )}
        </div>
      </div>
    </dialog>
  )
}