import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { clearHighScores, getAuthStatus, loginUrl, logout, type AuthStatus } from '../api/admin'

type AuthState = 'loading' | 'login' | 'no-access' | 'authenticated'

export function AdminPage() {
  const navigate = useNavigate()
  const [authState, setAuthState] = useState<AuthState>('loading')
  const [account, setAccount] = useState<AuthStatus | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [clearStatus, setClearStatus] = useState<string | null>(null)
  const loginFailed = new URLSearchParams(window.location.search).has('loginFailed')

  // A visitor who is not logged in is sent straight to the shared carle7.com login. After a failed login the page stays
  // (with an error and a button) instead, so it cannot loop. Logging out goes to the home page, not here.
  useEffect(() => {
    if (authState === 'login' && !loginFailed) window.location.replace(loginUrl)
  }, [authState, loginFailed])

  useEffect(() => {
    getAuthStatus()
      .then((status) => {
        setAccount(status)
        setAuthState(!status.loggedIn ? 'login' : status.isAdmin ? 'authenticated' : 'no-access')
      })
      .catch((err: unknown) => setError(err instanceof Error ? err.message : 'Failed to load admin page'))
  }, [])

  // Ends the session here, then goes to the identity provider to end its session too.
  async function handleLogout() {
    setBusy(true)
    try {
      const { logoutUrl } = await logout()
      window.location.href = logoutUrl
    } catch {
      window.location.reload()
    }
  }

  async function handleClearHighScores() {
    if (!window.confirm('Are you sure you want to clear the leaderboard? This cannot be undone.')) {
      return
    }
    setBusy(true)
    setClearStatus(null)
    try {
      await clearHighScores()
      setClearStatus('Leaderboard cleared.')
    } catch (err) {
      setClearStatus(err instanceof Error ? err.message : 'Failed to clear leaderboard')
    } finally {
      setBusy(false)
    }
  }

  if (error) {
    return (
      <main className="page">
        <h1>Admin</h1>
        <p className="form-error">{error}</p>
        <Link to="/" className="link admin-home-link">
          ← Back to Home
        </Link>
      </main>
    )
  }

  if (authState === 'loading') {
    return (
      <main className="page">
        <p>Loading…</p>
      </main>
    )
  }

  if (authState === 'login' && !loginFailed) {
    return (
      <main className="page">
        <p>Taking you to sign in…</p>
      </main>
    )
  }

  if (authState === 'login') {
    return (
      <main className="page">
        <h1>Sign-in failed</h1>
        <p className="form-error">Sorry, we couldn&apos;t sign you in. Please try again.</p>
        <a href={loginUrl} className="btn btn-primary">
          Try again
        </a>
        <Link to="/" className="link admin-home-link">
          ← Back to Home
        </Link>
      </main>
    )
  }

  if (authState === 'no-access') {
    return (
      <main className="page">
        <h1>No access</h1>
        <p>
          {account?.email ? `${account.email} is` : 'This account is'} signed in, but is not an admin of WordWang.
        </p>
        <button type="button" className="btn btn-secondary" onClick={handleLogout} disabled={busy}>
          Log Out
        </button>
        <Link to="/" className="link admin-home-link">
          ← Back to Home
        </Link>
      </main>
    )
  }

  return (
    <main className="page">
      <h1>Admin</h1>
      <button type="button" className="btn btn-secondary" onClick={handleClearHighScores} disabled={busy}>
        Clear Leaderboard
      </button>
      {clearStatus && <p className="form-success">{clearStatus}</p>}

      <button
        type="button"
        className="btn btn-secondary admin-audit-link"
        onClick={() => navigate('/admin/audit')}
      >
        View Audit Trail
      </button>

      <button type="button" className="btn btn-secondary admin-logout" onClick={handleLogout} disabled={busy}>
        Log Out
      </button>

      <Link to="/" className="link admin-home-link">
        ← Back to Home
      </Link>
    </main>
  )
}
