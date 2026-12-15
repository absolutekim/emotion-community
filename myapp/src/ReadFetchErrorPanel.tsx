type ReadFetchErrorPanelProps = {
  message: string
  retryLabel?: string
  retrying?: boolean
  onRetry: () => void
}

/** Shared read failure UI with a single retry action (no auto-retry). */
export default function ReadFetchErrorPanel({
  message,
  retryLabel = '다시 시도',
  retrying = false,
  onRetry,
}: ReadFetchErrorPanelProps) {
  return (
    <div className="read-fetch-error" role="alert">
      <p className="alert alert--error read-fetch-error__message">{message}</p>
      <button
        type="button"
        className="btn btn-ghost btn--compact read-fetch-error__retry"
        disabled={retrying}
        onClick={onRetry}
      >
        {retrying ? '불러오는 중…' : retryLabel}
      </button>
    </div>
  )
}