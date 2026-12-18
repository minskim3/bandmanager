export type Band = { code: string; name: string }
export type Member = { memberId: number; nickname: string }
export type Joined = Member & { token: string }

export class ApiError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(path, {
    ...init,
    headers: { 'Content-Type': 'application/json', ...init?.headers },
  })
  if (!res.ok) {
    const problem = await res.json().catch(() => null)
    throw new ApiError(res.status, problem?.detail ?? '잠시 후 다시 시도해 주세요')
  }
  return res.json()
}

export const createBand = (name: string) =>
  request<Band>('/api/bands', { method: 'POST', body: JSON.stringify({ name }) })

export const getBand = (code: string) => request<Band>(`/api/bands/${encodeURIComponent(code)}`)

export const joinBand = (code: string, nickname: string) =>
  request<Joined>(`/api/bands/${encodeURIComponent(code)}/members`, {
    method: 'POST',
    body: JSON.stringify({ nickname }),
  })

export const getMe = (code: string, token: string) =>
  request<Member>(`/api/bands/${encodeURIComponent(code)}/members/me`, {
    headers: { 'X-Member-Token': token },
  })

// FR-4: 기기에 밴드별 멤버 토큰을 저장한다
const tokenKey = (code: string) => `bandmanager.member.${code}`
export const loadToken = (code: string) => localStorage.getItem(tokenKey(code))
export const saveToken = (code: string, token: string) => localStorage.setItem(tokenKey(code), token)
export const clearToken = (code: string) => localStorage.removeItem(tokenKey(code))

export const inviteUrl = (code: string) => `${location.origin}/b/${code}`
