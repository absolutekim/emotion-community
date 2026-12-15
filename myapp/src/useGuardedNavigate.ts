import { useNavigate, type NavigateOptions, type To } from 'react-router-dom'

/** Router `useBlocker` handles unsaved navigation. */
export function useGuardedNavigate() {
  const navigate = useNavigate()
  return (to: To, options?: NavigateOptions) => navigate(to, options)
}