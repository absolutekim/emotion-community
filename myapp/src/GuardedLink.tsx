import { Link, type LinkProps } from 'react-router-dom'

/** Router `useBlocker` handles unsaved navigation; this is a semantic alias for Link. */
export default function GuardedLink(props: LinkProps) {
  return <Link {...props} />
}