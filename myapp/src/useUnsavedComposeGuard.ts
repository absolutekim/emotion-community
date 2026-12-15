import { useCallback, useEffect } from 'react'
import { useOptionalUnsavedLeave } from './UnsavedLeaveProvider.tsx'

export function useUnsavedComposeGuard(
  id: string,
  isDirty: boolean,
  onDiscard?: () => void,
): void {
  const leave = useOptionalUnsavedLeave()

  useEffect(() => {
    if (!leave) {
      return
    }
    leave.register(id, {
      isDirty: () => isDirty,
      onDiscard,
    })
    return () => leave.unregister(id)
  }, [id, isDirty, onDiscard, leave])
}

export function useRequestLeave() {
  const leave = useOptionalUnsavedLeave()
  return useCallback(
    (action: () => void, discard?: () => void) => {
      if (leave) {
        leave.requestLeave(action, discard)
        return
      }
      action()
    },
    [leave],
  )
}