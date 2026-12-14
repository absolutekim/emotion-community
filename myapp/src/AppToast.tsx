import { useEffect } from 'react'

export const LOGOUT_TOAST_MESSAGE = '로그아웃되었습니다.'
export const LOGOUT_TOAST_DURATION_MS = 2500

type AppToastProps = {
  message: string
  durationMs?: number
  onClose: () => void
}

export default function AppToast({
  message,
  durationMs = LOGOUT_TOAST_DURATION_MS,
  onClose,
}: AppToastProps) {
  useEffect(() => {
    const timer = window.setTimeout(onClose, durationMs)
    return () => window.clearTimeout(timer)
  }, [durationMs, onClose])

  return (
    <div className="app-toast" role="status" aria-live="polite" aria-atomic="true">
      <p className="app-toast__message">{message}</p>
    </div>
  )
}