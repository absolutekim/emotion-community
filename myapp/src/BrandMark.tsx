/** 펼친 일기장 + 낮 해 / 밤 초승달 — `data-theme`에 따라 CSS로 전환 */
export default function BrandMark({ className = '' }: { className?: string }) {
  return (
    <svg
      className={`brand-mark ${className}`.trim()}
      viewBox="0 0 40 32"
      width="40"
      height="32"
      aria-hidden="true"
      focusable="false"
    >
      <g className="brand-mark__book" fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round">
        <path className="brand-mark__page brand-mark__page--left" d="M20 26 L20 8 Q12 7 8 11 Q6 16 8 22 Q11 27 20 26" />
        <path className="brand-mark__page brand-mark__page--right" d="M20 26 L20 8 Q28 7 32 11 Q34 16 32 22 Q29 27 20 26" />
        <path
          className="brand-mark__spine"
          d="M20 7.5 L20 26.5"
          strokeWidth="2.1"
          opacity="0.78"
        />
        <path d="M20 8 L20 26" strokeWidth="0.65" opacity="0.35" />
      </g>
      <g className="brand-mark__celestial">
        <circle className="brand-mark__sun" cx="20" cy="11" r="3.25" fill="var(--ec-brand-sun)" stroke="none" />
        <g className="brand-mark__sun-rays" stroke="var(--ec-brand-sun)" strokeWidth="1.1" strokeLinecap="round">
          <line x1="20" y1="4.5" x2="20" y2="6.2" />
          <line x1="26.2" y1="6.8" x2="25" y2="8.2" />
          <line x1="13.8" y1="6.8" x2="15" y2="8.2" />
        </g>
        <path
          className="brand-mark__moon"
          d="M23.5 8.5 A4.2 4.2 0 1 0 23.5 15.5 A3.1 3.1 0 1 1 23.5 8.5"
          fill="var(--ec-brand-moon)"
          stroke="none"
        />
      </g>
    </svg>
  )
}