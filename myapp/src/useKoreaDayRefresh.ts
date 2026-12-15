import { useEffect, useRef } from 'react'
import { koreaLocalDateKey, msUntilKoreaMidnight } from './koreaDate.ts'

/**
 * Invokes {@link onDayChange} when the Korea calendar day changes — at local midnight
 * or when the tab becomes visible again after crossing midnight.
 */
export function useKoreaDayRefresh(onDayChange: () => void) {
  const onDayChangeRef = useRef(onDayChange)
  onDayChangeRef.current = onDayChange
  const dateKeyRef = useRef(koreaLocalDateKey())

  useEffect(() => {
    function checkDayChange() {
      const nextKey = koreaLocalDateKey()
      if (nextKey !== dateKeyRef.current) {
        dateKeyRef.current = nextKey
        onDayChangeRef.current()
      }
    }

    function scheduleMidnight(): number {
      const delay = msUntilKoreaMidnight()
      return window.setTimeout(() => {
        checkDayChange()
        timerId = scheduleMidnight()
      }, delay)
    }

    let timerId = scheduleMidnight()

    function onVisibility() {
      if (document.visibilityState === 'visible') {
        checkDayChange()
      }
    }
    document.addEventListener('visibilitychange', onVisibility)

    return () => {
      window.clearTimeout(timerId)
      document.removeEventListener('visibilitychange', onVisibility)
    }
  }, [])
}