import type { ThemeMode } from './themePreference.ts'

type ThemeToggleProps = {
  theme: ThemeMode
  onToggle: () => void
}

export default function ThemeToggle({ theme, onToggle }: ThemeToggleProps) {
  const nextLabel = theme === 'day' ? '밤 테마로 전환' : '낮 테마로 전환'
  const icon = theme === 'day' ? '☀' : '☾'

  return (
    <button
      type="button"
      className="theme-toggle"
      onClick={onToggle}
      aria-label={nextLabel}
      title={nextLabel}
    >
      <span className="theme-toggle__icon" aria-hidden>
        {icon}
      </span>
      <span className="theme-toggle__text">{theme === 'day' ? '낮' : '밤'}</span>
    </button>
  )
}