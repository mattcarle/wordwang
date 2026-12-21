import { API_BASE, del, get, post } from './client'
import type { AuditPageResponse } from '../types/admin'

export interface AuthStatus {
  name: string | null
  email: string | null
  loggedIn: boolean
  isAdmin: boolean
}

export function getAuthStatus(): Promise<AuthStatus> {
  return get('/api/auth/status')
}

/** Where a browser goes to log in: the backend sends it on to the shared identity provider. */
export const loginUrl = `${API_BASE}/api/auth/login`

/** Ends the session here; the response says where to go to end the identity provider's session too. */
export function logout(): Promise<{ logoutUrl: string }> {
  return post('/api/auth/logout')
}

export function getMe(): Promise<void> {
  return get('/api/admin/me')
}

export function clearHighScores(): Promise<void> {
  return del('/api/admin/highscores')
}

export interface AuditQuery {
  page: number
  size: number
  from?: string
  to?: string
}

export function getAuditTrail({ page, size, from, to }: AuditQuery): Promise<AuditPageResponse> {
  const params = new URLSearchParams({ page: String(page), size: String(size) })
  if (from) params.set('from', from)
  if (to) params.set('to', to)
  return get(`/api/admin/audit?${params.toString()}`)
}
