import { createContext, useContext, type ReactNode } from 'react'
import type { AuthSessionKind } from './AuthSection.tsx'
import type { UserResponse } from './api/auth.ts'

export type AppShellContextValue = {
  authUser: UserResponse | null
  authReady: boolean
  authSessionKind: AuthSessionKind
  onAuthChange: (user: UserResponse | null) => void
  onLogoutSuccess: () => void
  onProtectedAuthLost: () => void
  onPasswordChangeSuccess: () => void
  onWithdrawSuccess: () => void
  registerClearDiary: (fn: () => void) => void
  registerStashDiaryDraft: (fn: () => void) => void
  registerAuthRetry: (fn: () => void) => void
  showAppToast: (message: string) => void
}

const AppShellContext = createContext<AppShellContextValue | null>(null)

export function AppShellProvider({
  value,
  children,
}: {
  value: AppShellContextValue
  children: ReactNode
}) {
  return <AppShellContext.Provider value={value}>{children}</AppShellContext.Provider>
}

export function useAppShell(): AppShellContextValue {
  const ctx = useContext(AppShellContext)
  if (!ctx) {
    throw new Error('useAppShell must be used within AppShellProvider')
  }
  return ctx
}