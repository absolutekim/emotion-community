/** 홈 전용: 로고 곡선을 이어 지평선·햇살/달빛 장식 (본문 위 레이어) */
export default function HomeBrandScene() {
  return (
    <div className="home-brand-scene" aria-hidden="true">
      <svg
        className="home-brand-scene__svg"
        viewBox="-48 0 448 220"
        preserveAspectRatio="xMaxYMin meet"
      >
        <defs>
          <linearGradient id="home-horizon-left-fade" x1="-48" y1="0" x2="72" y2="0" gradientUnits="userSpaceOnUse">
            <stop offset="0%" stopColor="var(--ec-home-bg-accent)" stopOpacity="1" />
            <stop offset="45%" stopColor="var(--ec-home-horizon-fill)" stopOpacity="0.15" />
            <stop offset="100%" stopColor="var(--ec-home-horizon-fill)" stopOpacity="1" />
          </linearGradient>
          <radialGradient id="home-sun-glow" cx="72%" cy="18%" r="45%">
            <stop offset="0%" stopColor="var(--ec-home-glow-strong)" stopOpacity="0.55" />
            <stop offset="55%" stopColor="var(--ec-home-glow-soft)" stopOpacity="0.2" />
            <stop offset="100%" stopColor="var(--ec-home-glow-soft)" stopOpacity="0" />
          </radialGradient>
          <radialGradient id="home-moon-glow" cx="74%" cy="16%" r="40%">
            <stop offset="0%" stopColor="var(--ec-home-glow-strong)" stopOpacity="0.4" />
            <stop offset="70%" stopColor="var(--ec-home-glow-soft)" stopOpacity="0.08" />
            <stop offset="100%" stopColor="transparent" stopOpacity="0" />
          </radialGradient>
        </defs>
        <rect className="home-brand-scene__wash" x="-48" width="448" height="220" fill="url(#home-sun-glow)" />
        <rect
          className="home-brand-scene__wash home-brand-scene__wash--night"
          x="-48"
          width="448"
          height="220"
          fill="url(#home-moon-glow)"
        />
        <path
          className="home-brand-scene__horizon"
          d="M -48 148 Q 48 122 152 126 Q 228 132 352 112 L 400 108 L 400 220 L -48 220 Z"
          fill="url(#home-horizon-left-fade)"
        />
        <path
          className="home-brand-scene__horizon-line"
          d="M -20 144 Q 88 120 200 128 Q 312 136 400 108"
          fill="none"
          stroke="var(--ec-home-horizon-stroke)"
          strokeWidth="2.5"
          strokeLinecap="round"
        />
        <g className="home-brand-scene__sun-detail">
          <circle cx="310" cy="52" r="22" fill="var(--ec-home-glow-soft)" opacity="0.65" />
          <circle cx="310" cy="52" r="11" fill="var(--ec-brand-sun)" />
        </g>
        <g className="home-brand-scene__moon-detail">
          <circle cx="318" cy="48" r="18" fill="var(--ec-home-glow-soft)" opacity="0.5" />
          <path
            d="M328 40 A14 14 0 1 0 328 58 A10 10 0 1 1 328 40"
            fill="var(--ec-brand-moon)"
          />
        </g>
      </svg>
    </div>
  )
}