import {
  createContext,
  useCallback,
  useContext,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react'
import { createPortal } from 'react-dom'
import { useBeforeUnload, useBlocker, type BlockerFunction } from 'react-router-dom'
import UnsavedLeaveDialog from './UnsavedLeaveDialog.tsx'
import { isUnsavedLeaveBypassed, withUnsavedLeaveBypass } from './unsavedLeaveBypass.ts'

type LeaveAction = () => void

type Registration = {
  isDirty: () => boolean
  onDiscard?: () => void
}

type UnsavedLeaveContextValue = {
  requestLeave: (action: LeaveAction, discard?: () => void) => void
  register: (id: string, registration: Registration) => void
  unregister: (id: string) => void
}

const UnsavedLeaveContext = createContext<UnsavedLeaveContextValue | null>(null)

export function useUnsavedLeave(): UnsavedLeaveContextValue {
  const ctx = useContext(UnsavedLeaveContext)
  if (!ctx) {
    throw new Error('useUnsavedLeave must be used within UnsavedLeaveProvider')
  }
  return ctx
}

export function useOptionalUnsavedLeave(): UnsavedLeaveContextValue | null {
  return useContext(UnsavedLeaveContext)
}

function anyDirty(registrations: Map<string, Registration>): boolean {
  for (const entry of registrations.values()) {
    if (entry.isDirty()) {
      return true
    }
  }
  return false
}

function discardAllDirty(registrations: Map<string, Registration>): void {
  for (const entry of registrations.values()) {
    if (entry.isDirty()) {
      entry.onDiscard?.()
    }
  }
}

function locationsDiffer(
  current: { pathname: string; search: string; hash: string },
  next: { pathname: string; search: string; hash: string },
): boolean {
  return (
    current.pathname !== next.pathname ||
    current.search !== next.search ||
    current.hash !== next.hash
  )
}

export function UnsavedLeaveProvider({ children }: { children: ReactNode }) {
  const registrationsRef = useRef(new Map<string, Registration>())
  const [, bump] = useState(0)
  const pendingActionRef = useRef<LeaveAction | null>(null)
  const pendingDiscardRef = useRef<(() => void) | null>(null)
  const [manualDialogOpen, setManualDialogOpen] = useState(false)
  const [registrationVersion, setRegistrationVersion] = useState(0)

  const register = useCallback((id: string, registration: Registration) => {
    registrationsRef.current.set(id, registration)
    setRegistrationVersion((v) => v + 1)
    bump((n) => n + 1)
  }, [])

  const unregister = useCallback((id: string) => {
    registrationsRef.current.delete(id)
    setRegistrationVersion((v) => v + 1)
    bump((n) => n + 1)
  }, [])

  const shouldBlockNavigation = useCallback<BlockerFunction>(
    ({ currentLocation, nextLocation }) => {
      if (isUnsavedLeaveBypassed()) {
        return false
      }
      if (!anyDirty(registrationsRef.current)) {
        return false
      }
      return locationsDiffer(currentLocation, nextLocation)
    },
    [registrationVersion],
  )

  const blocker = useBlocker(shouldBlockNavigation)

  const requestLeave = useCallback((action: LeaveAction, discard?: () => void) => {
    if (isUnsavedLeaveBypassed() || !anyDirty(registrationsRef.current)) {
      action()
      return
    }
    pendingActionRef.current = action
    pendingDiscardRef.current = discard ?? null
    setManualDialogOpen(true)
  }, [])

  const dialogOpen = manualDialogOpen || blocker.state === 'blocked'

  const handleStay = useCallback(() => {
    pendingActionRef.current = null
    pendingDiscardRef.current = null
    setManualDialogOpen(false)
    if (blocker.state === 'blocked') {
      blocker.reset()
    }
  }, [blocker])

  const handleLeave = useCallback(() => {
    if (blocker.state === 'blocked') {
      setManualDialogOpen(false)
      withUnsavedLeaveBypass(() => {
        discardAllDirty(registrationsRef.current)
        blocker.proceed()
      })
      return
    }

    const action = pendingActionRef.current
    const discard = pendingDiscardRef.current
    pendingActionRef.current = null
    pendingDiscardRef.current = null
    setManualDialogOpen(false)
    if (!action) {
      return
    }
    withUnsavedLeaveBypass(() => {
      if (discard) {
        discard()
      } else {
        discardAllDirty(registrationsRef.current)
      }
      action()
    })
  }, [blocker])

  useBeforeUnload(
    useCallback(
      (event) => {
        if (isUnsavedLeaveBypassed() || !anyDirty(registrationsRef.current)) {
          return
        }
        event.preventDefault()
      },
      [registrationVersion],
    ),
  )

  const value = useMemo(
    () => ({ requestLeave, register, unregister }),
    [requestLeave, register, unregister],
  )

  const [dialogPortalTarget, setDialogPortalTarget] = useState<HTMLElement | null>(null)
  useLayoutEffect(() => {
    setDialogPortalTarget(document.querySelector<HTMLElement>('.app-shell'))
  }, [])

  const leaveDialog = (
    <UnsavedLeaveDialog open={dialogOpen} onStay={handleStay} onLeave={handleLeave} />
  )

  return (
    <UnsavedLeaveContext.Provider value={value}>
      {children}
      {dialogPortalTarget ? createPortal(leaveDialog, dialogPortalTarget) : leaveDialog}
    </UnsavedLeaveContext.Provider>
  )
}