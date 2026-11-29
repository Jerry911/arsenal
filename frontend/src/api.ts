// Thin fetch wrapper: sends the CSRF token from the XSRF-TOKEN cookie and turns errors into ApiError.

export class ApiError extends Error {
  status: number
  code: string
  fields?: Record<string, string>
  constructor(status: number, code: string, message: string, fields?: Record<string, string>) {
    super(message)
    this.status = status
    this.code = code
    this.fields = fields
  }
}

function xsrf(): string {
  const m = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/)
  return m ? decodeURIComponent(m[1]) : ''
}

let csrfReady: Promise<unknown> | null = null
export function ensureCsrf() {
  if (!csrfReady || !xsrf()) csrfReady = fetch('/api/auth/csrf', { credentials: 'same-origin' })
  return csrfReady
}

let onUnauthorized: (() => void) | null = null
export function setUnauthorizedHandler(fn: () => void) {
  onUnauthorized = fn
}

export async function api<T = unknown>(path: string, options: { method?: string; body?: unknown; raw?: boolean } = {}): Promise<T> {
  const method = options.method ?? 'GET'
  const headers: Record<string, string> = { Accept: 'application/json' }
  let body: BodyInit | undefined
  if (method !== 'GET') {
    await ensureCsrf()
    headers['X-XSRF-TOKEN'] = xsrf()
  }
  if (options.body instanceof FormData) {
    body = options.body
  } else if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json'
    body = JSON.stringify(options.body)
  }
  const res = await fetch(path, { method, headers, body, credentials: 'same-origin' })
  if (res.status === 401 && !path.startsWith('/api/auth/')) onUnauthorized?.()
  if (!res.ok) {
    let data: { error?: string; message?: string; fields?: Record<string, string> } = {}
    try {
      data = await res.json()
    } catch {
      /* not json */
    }
    throw new ApiError(res.status, data.error ?? 'http_' + res.status, data.message ?? res.statusText, data.fields)
  }
  if (options.raw) return res as unknown as T
  if (res.status === 204) return undefined as T
  const type = res.headers.get('content-type') ?? ''
  return (type.includes('json') ? res.json() : res.text()) as Promise<T>
}

/** Fetches a file (PDF, CSV, JSON) and either opens or downloads it. */
export async function downloadFile(path: string, fallbackName: string, open = false) {
  const res = await api<Response>(path, { raw: true })
  const blob = await res.blob()
  const cd = res.headers.get('content-disposition') ?? ''
  const name = /filename="?([^";]+)"?/.exec(cd)?.[1] ?? fallbackName
  const url = URL.createObjectURL(blob)
  if (open) {
    window.open(url, '_blank', 'noopener')
  } else {
    const a = document.createElement('a')
    a.href = url
    a.download = name
    document.body.appendChild(a)
    a.click()
    a.remove()
  }
  setTimeout(() => URL.revokeObjectURL(url), 60_000)
}

// ---------- types shared with the backend ----------

export type Role = 'USER' | 'STAFF' | 'ADMIN'

export interface SessionUser {
  id: number
  email: string
  firstName: string
  lastName: string
  role: Role
  language: Lang
  privacyAccepted: boolean
  rangeSharingAccepted: boolean
}

export type Lang = 'nl' | 'fr' | 'en'

export interface PublicInfo {
  name: string
  version: string
  setupRequired: boolean
  rangeMode: boolean
  registrationOpen: boolean
  rangeName?: string
  rangeAddress?: string
  rangeEmail?: string
  rangePhone?: string
  privacyContact?: string
  dataRetentionMonths: number
  mailEnabled: boolean
}

export const PROVINCES = [
  'ANTWERPEN', 'LIMBURG', 'OOST_VLAANDEREN', 'WEST_VLAANDEREN', 'VLAAMS_BRABANT',
  'BRABANT_WALLON', 'HAINAUT', 'LIEGE', 'LUXEMBOURG', 'NAMUR', 'BRUSSELS',
] as const
export type Province = (typeof PROVINCES)[number]

export interface Profile {
  id?: number
  email: string
  role?: Role
  firstName: string
  lastName: string
  birthDate?: string | null
  birthPlace?: string | null
  nationalNumber?: string | null
  nationality?: string | null
  profession?: string | null
  phone?: string | null
  mobile?: string | null
  street?: string | null
  houseNumber?: string | null
  box?: string | null
  postalCode?: string | null
  city?: string | null
  country?: string | null
  province?: Province | null
  language: Lang
  reminderEmails: boolean
  rangeEmails: boolean
  privacyAcceptedAt?: string
  rangeSharingAcceptedAt?: string
  createdAt?: string
}

export const WEAPON_CATEGORIES = ['PISTOL', 'REVOLVER', 'RIFLE', 'CARBINE', 'SHOTGUN', 'BLACK_POWDER', 'AIR_WEAPON', 'OTHER'] as const
export const ACTION_TYPES = ['SEMI_AUTOMATIC', 'BOLT_ACTION', 'LEVER_ACTION', 'PUMP_ACTION', 'BREAK_ACTION', 'SINGLE_SHOT', 'REVOLVER', 'OTHER'] as const
export const WEAPON_STATUSES = ['PLANNED', 'APPLIED', 'OWNED', 'DISPOSED'] as const
export const LEGAL_BASES = ['MODEL4', 'SPORT_SHOOTER_LICENCE', 'HUNTING_PERMIT', 'FREELY_AVAILABLE', 'OTHER'] as const
export const LICENCE_TYPES = [
  'MODEL4', 'SPORT_SHOOTER_LICENCE', 'PROVISIONAL_SPORT_SHOOTER_LICENCE', 'HUNTING_PERMIT',
  'EUROPEAN_FIREARMS_PASS', 'MODEL9', 'CLUB_MEMBERSHIP', 'MEDICAL_CERTIFICATE', 'OTHER',
] as const
export const MODEL4_REASONS = [
  'SPORT_SHOOTING', 'RECREATIONAL_SHOOTING', 'HUNTING', 'COLLECTOR', 'RISK_ACTIVITY', 'SELF_DEFENCE',
  'HISTORICAL_FOLKLORE_SCIENTIFIC', 'PASSIVE_POSSESSION',
] as const
export const ATTACHMENTS = [
  'ID_COPY', 'MEDICAL_CERTIFICATE', 'SPORT_LICENCE_COPY', 'CLUB_MEMBERSHIP', 'THEORY_PRACTICAL_EXAM',
  'COHABITANT_CONSENT', 'HUNTING_PERMIT_COPY', 'PURCHASE_DOCUMENT', 'PREVIOUS_LICENCE',
] as const

export interface Weapon {
  id?: number
  category: (typeof WEAPON_CATEGORIES)[number]
  actionType?: (typeof ACTION_TYPES)[number] | null
  make: string
  model?: string | null
  calibre?: string | null
  serialNumber?: string | null
  capacity?: number | null
  barrelLengthMm?: number | null
  totalLengthMm?: number | null
  status: (typeof WEAPON_STATUSES)[number]
  legalBasis?: (typeof LEGAL_BASES)[number] | null
  acquiredOn?: string | null
  acquiredFrom?: string | null
  disposedOn?: string | null
  disposedTo?: string | null
  notes?: string | null
}

export interface Licence {
  id?: number
  type: (typeof LICENCE_TYPES)[number]
  number?: string | null
  issuingAuthority?: string | null
  issuedOn?: string | null
  expiresOn?: string | null
  weaponId?: number | null
  notes?: string | null
  state?: 'VALID' | 'EXPIRING' | 'EXPIRED'
  daysLeft?: number | null
}

export interface Model4WeaponItem {
  weaponId?: number | null
  category: Weapon['category']
  actionType?: Weapon['actionType']
  make: string
  model?: string | null
  calibre?: string | null
  serialNumber?: string | null
  capacity?: number | null
  barrelLengthMm?: number | null
  totalLengthMm?: number | null
  saveToInventory?: boolean
}

export interface Model4Payload {
  province: Province
  language?: 'nl' | 'fr' | null
  reason: (typeof MODEL4_REASONS)[number]
  reasonDetails?: string
  weapons: Model4WeaponItem[]
  seller: { type: string; name?: string; approvalNumber?: string; address?: string }
  sportLicenceNumber?: string
  sportLicenceExpiry?: string | null
  clubName?: string
  huntingPermitNumber?: string
  place?: string
  date?: string | null
  attachments: string[]
  remarks?: string
  builtInLayout?: boolean
}

export interface Model4Summary {
  id: number
  province: Province
  reason: string
  status: string
  weaponCount: number
  firstWeapon: string
  createdAt: string
  payload: Model4Payload
}

export interface Visit {
  id: number
  userId: number
  firstName: string
  lastName: string
  checkedInAt: string
  checkedOutAt?: string
  lane?: string
  licenceSummary?: string
}

export interface Member {
  id: number
  firstName: string
  lastName: string
  email: string
  phone?: string
  mobile?: string
  street?: string
  houseNumber?: string
  box?: string
  postalCode?: string
  city?: string
  birthDate?: string
  rangeEmails: boolean
  licences: { type: string; number?: string; expiresOn?: string; valid: boolean }[]
  validLicence: boolean
  checkedIn: boolean
  lastVisit?: string
}
