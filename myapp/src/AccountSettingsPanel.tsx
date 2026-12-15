import { useEffect, useRef, useState, type FormEvent } from 'react'
import { changePassword } from './api/auth.ts'
import PasswordField from './PasswordField.tsx'
import { handleProfileApiFailure } from './profileApiFailure.ts'

type AccountSettingsPanelProps = {
  open: boolean
  onClose: () => void
  onPasswordChangeSuccess: () => void
  onProtectedAuthLost: () => void
}

function clearFields(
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
  onProtectedAuthLost,
}: AccountSettingsPanelProps) {
  const dialogRef = useRef<HTMLDialogElement>(null)
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [formError, setFormError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)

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
      clearFields(setCurrentPassword, setNewPassword, setConfirmPassword, setFormError)
    }
  }, [open])

  function handleClose() {
    clearFields(setCurrentPassword, setNewPassword, setConfirmPassword, setFormError)
    onClose()
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (saving) return
    setFormError(null)
    setSaving(true)
    const result = await changePassword(currentPassword, newPassword, confirmPassword)
    setSaving(false)
    if (result.ok) {
      clearFields(setCurrentPassword, setNewPassword, setConfirmPassword, setFormError)
      onClose()
      onPasswordChangeSuccess()
      return
    }
    if (await handleProfileApiFailure(result, onProtectedAuthLost)) {
      clearFields(setCurrentPassword, setNewPassword, setConfirmPassword, setFormError)
      return
    }
    if (result.status === 429) {
      setFormError(result.message ?? '비밀번호 변경 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.')
      return
    }
    setFormError(result.message ?? '비밀번호 변경에 실패했습니다. 다시 시도해 주세요.')
  }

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
          <h2 className="profile-edit-dialog__title">계정 설정</h2>
          <button type="button" className="btn btn-ghost btn--compact" onClick={handleClose}>
            닫기
          </button>
        </header>
        <div className="profile-edit-dialog__body account-settings account-settings--dialog">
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
          </form>
        </div>
      </div>
    </dialog>
  )
}