import { NavLink, type NavLinkProps } from 'react-router-dom'

/** Router `useBlocker` handles unsaved navigation; this is a semantic alias for NavLink. */
export default function GuardedNavLink(props: NavLinkProps) {
  return <NavLink {...props} />
}