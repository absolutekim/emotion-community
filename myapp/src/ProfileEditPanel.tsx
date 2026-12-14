import { useEffect, useRef } from 'react'
import type { UserResponse } from './api/auth.ts'
import NicknameSettingsCard from './NicknameSettingsCard.tsx'
import ProfileAvatarUpload from './ProfileAvatarUpload.tsx'
import ProfileBackgroundUpload from './ProfileBackgroundUpload.tsx'
import TodayEmotionPublicSettingsCard from './TodayEmotionPublicSettingsCard.tsx'

type ProfileEditPanelProps = {
  open: boolean
  onClose: () => void
  authUser: UserResponse
  onAuthUserChange: (user: UserResponse) => void
  onProtectedAuthLost: () => void
}

export default function ProfileEditPanel({
  open,
  onClose,
  authUser,
  onAuthUserChange,
  onProtectedAuthLost,
}: ProfileEditPanelProps) {
  const dialogRef = useRef<HTMLDialogElement>(null)

  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog) return
    if (open && !dialog.open) {
      dialog.showModal()
    } else if (!open && dialog.open) {
      dialog.close()
    }
  }, [open])

  return (
    <dialog
      ref={dialogRef}
      className="profile-edit-dialog"
      onClose={onClose}
      onCancel={(event) => {
        event.preventDefault()
        onClose()
      }}
    >
      <div className="profile-edit-dialog__inner">
        <header className="profile-edit-dialog__header">
          <h2 className="profile-edit-dialog__title">프로필 편집</h2>
          <button type="button" className="btn btn-ghost btn--compact" onClick={onClose}>
            닫기
          </button>
        </header>
        <div className="profile-edit-dialog__body account-settings account-settings--dialog">
          <ProfileAvatarUpload
            authUser={authUser}
            onAuthUserChange={onAuthUserChange}
            onProtectedAuthLost={onProtectedAuthLost}
          />
          <ProfileBackgroundUpload
            authUser={authUser}
            onAuthUserChange={onAuthUserChange}
            onProtectedAuthLost={onProtectedAuthLost}
          />
          <NicknameSettingsCard
            authUser={authUser}
            onAuthUserChange={onAuthUserChange}
            onProtectedAuthLost={onProtectedAuthLost}
          />
          <TodayEmotionPublicSettingsCard
            authUser={authUser}
            onAuthUserChange={onAuthUserChange}
            onProtectedAuthLost={onProtectedAuthLost}
          />
        </div>
      </div>
    </dialog>
  )
}