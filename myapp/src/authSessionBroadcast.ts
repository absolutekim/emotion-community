const CHANNEL_NAME = 'ec-auth-session-sync'

export type AuthSessionBroadcastPayload =
  | {
      type: 'auth-sync'
      sourceTabId: string
    }
  | {
      type: 'password-changed'
      sourceTabId: string
    }
  | {
      type: 'account-withdrawn'
      sourceTabId: string
    }

export type AuthSessionBroadcastApi = {
  postAuthSync: () => void
  postPasswordChanged: () => void
  postAccountWithdrawn: () => void
  dispose: () => void
}

function createTabId(): string {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) {
    return crypto.randomUUID()
  }
  return `tab_${Date.now()}_${Math.random().toString(36).slice(2)}`
}

export function createAuthSessionBroadcast(handlers: {
  onAuthSyncFromOtherTab: () => void
  onPasswordChangedFromOtherTab: () => void
  onAccountWithdrawnFromOtherTab: () => void
}): AuthSessionBroadcastApi {
  const tabId = createTabId()
  let handlingRemoteSync = false

  const channel =
    typeof BroadcastChannel !== 'undefined' ? new BroadcastChannel(CHANNEL_NAME) : null

  const onMessage = (event: MessageEvent<AuthSessionBroadcastPayload>) => {
    const data = event.data
    if (!data || data.sourceTabId === tabId) {
      return
    }
    handlingRemoteSync = true
    try {
      if (data.type === 'auth-sync') {
        handlers.onAuthSyncFromOtherTab()
      } else if (data.type === 'password-changed') {
        handlers.onPasswordChangedFromOtherTab()
      } else if (data.type === 'account-withdrawn') {
        handlers.onAccountWithdrawnFromOtherTab()
      }
    } finally {
      handlingRemoteSync = false
    }
  }

  if (channel) {
    channel.addEventListener('message', onMessage)
  }

  return {
    postAuthSync() {
      if (handlingRemoteSync || !channel) {
        return
      }
      const payload: AuthSessionBroadcastPayload = { type: 'auth-sync', sourceTabId: tabId }
      channel.postMessage(payload)
    },
    postPasswordChanged() {
      if (handlingRemoteSync || !channel) {
        return
      }
      const payload: AuthSessionBroadcastPayload = { type: 'password-changed', sourceTabId: tabId }
      channel.postMessage(payload)
    },
    postAccountWithdrawn() {
      if (handlingRemoteSync || !channel) {
        return
      }
      const payload: AuthSessionBroadcastPayload = { type: 'account-withdrawn', sourceTabId: tabId }
      channel.postMessage(payload)
    },
    dispose() {
      if (channel) {
        channel.removeEventListener('message', onMessage)
        channel.close()
      }
    },
  }
}