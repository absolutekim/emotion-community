import { useLayoutEffect, useRef } from 'react'

const MESSAGE =
  '작성 중인 내용이 있습니다. 나가면 저장하지 않은 내용이 사라집니다.'

type Props = {
  open: boolean
  onStay: () => void
  onLeave: () => void
}

export default function UnsavedLeaveDialog({ open, onStay, onLeave }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null)

  useLayoutEffect(() => {
    const dialog = dialogRef.current
    if (!dialog) return
    if (open) {
      if (!dialog.open) {
        dialog.showModal()
      }
    } else if (dialog.open) {
      dialog.close()
    }
  }, [open])

  return (
    <dialog
      ref={dialogRef}
      className="profile-edit-dialog unsaved-leave-dialog"
      aria-labelledby="unsaved-leave-title"
      onClose={onStay}
      onCancel={(event) => {
        event.preventDefault()
        onStay()
      }}
    >
      <div className="profile-edit-dialog__inner unsaved-leave-dialog__inner">
        <header className="profile-edit-dialog__header">
          <h2 id="unsaved-leave-title" className="profile-edit-dialog__title">
            작성 중
          </h2>
        </header>
        <div className="profile-edit-dialog__body unsaved-leave-dialog__body">
          <p className="unsaved-leave-dialog__message">{MESSAGE}</p>
          <div className="btn-row btn-row--end unsaved-leave-dialog__actions">
            <button type="button" className="btn btn-primary" onClick={onStay}>
              계속 작성하기
            </button>
            <button type="button" className="btn btn-secondary" onClick={onLeave}>
              나가기
            </button>
          </div>
        </div>
      </div>
    </dialog>
  )
}