import { useId, useState } from 'react'

type PasswordFieldProps = {
  id: string
  label: string
  value: string
  onChange: (value: string) => void
  autoComplete: 'current-password' | 'new-password'
  disabled?: boolean
  error?: string | null
}

function EyeIcon({ open }: { open: boolean }) {
  if (open) {
    return (
      <svg width="20" height="20" viewBox="0 0 24 24" aria-hidden focusable="false">
        <path
          fill="currentColor"
          d="M12 5c-5.5 0-9.5 4.2-11 7 1.5 2.8 5.5 7 11 7s9.5-4.2 11-7c-1.5-2.8-5.5-7-11-7zm0 11.5a4.5 4.5 0 1 1 0-9 4.5 4.5 0 0 1 0 9z"
        />
        <path fill="currentColor" d="M4 4l16 16-1.2 1.2L2.8 5.2 4 4z" />
      </svg>
    )
  }
  return (
    <svg width="20" height="20" viewBox="0 0 24 24" aria-hidden focusable="false">
      <path
        fill="currentColor"
        d="M12 5c-5.5 0-9.5 4.2-11 7 1.5 2.8 5.5 7 11 7s9.5-4.2 11-7c-1.5-2.8-5.5-7-11-7zm0 11.5a4.5 4.5 0 1 1 0-9 4.5 4.5 0 0 1 0 9zm0-7a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z"
      />
    </svg>
  )
}

export default function PasswordField({
  id,
  label,
  value,
  onChange,
  autoComplete,
  disabled = false,
  error,
}: PasswordFieldProps) {
  const [visible, setVisible] = useState(false)
  const hintId = useId()

  return (
    <div className="field-block password-field-block">
      <label className="field-label" htmlFor={id}>
        {label}
      </label>
      <div className="password-field-row">
        <input
          id={id}
          className="field password-field-row__input"
          type={visible ? 'text' : 'password'}
          value={value}
          onChange={(event) => onChange(event.target.value)}
          autoComplete={autoComplete}
          disabled={disabled}
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? hintId : undefined}
        />
        <button
          type="button"
          className="btn btn-ghost btn--compact password-field-row__toggle"
          onClick={() => setVisible((v) => !v)}
          disabled={disabled}
          aria-pressed={visible}
          aria-label={visible ? '비밀번호 숨기기' : '비밀번호 표시'}
        >
          <EyeIcon open={visible} />
        </button>
      </div>
      {error ? (
        <p id={hintId} className="alert alert--error" role="alert">
          {error}
        </p>
      ) : null}
    </div>
  )
}