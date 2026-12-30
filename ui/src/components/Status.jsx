export function Loading({ label = 'Loading…' }) {
  return <p className="status" role="status">{label}</p>
}

export function ErrorNote({ message }) {
  if (!message) {
    return null
  }
  return <p className="status error" role="alert">{message}</p>
}

export function Empty({ children }) {
  return <p className="status muted">{children}</p>
}
