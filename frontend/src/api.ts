export type Band = { code: string; name: string }
export type Member = { memberId: number; nickname: string }
export type Joined = Member & { token: string }
// FR-3: 입장할 때 고르는 파트. 순서대로 선택지에 보인다
export const SESSIONS = [
  { value: 'VOCAL', label: '보컬' },
  { value: 'GUITAR', label: '기타' },
  { value: 'BASS', label: '베이스' },
  { value: 'DRUM', label: '드럼' },
  { value: 'KEYBOARD', label: '키보드' },
  { value: 'ETC', label: '그 외' },
] as const
export type Session = (typeof SESSIONS)[number]['value']
// session: FR-3 이전에 들어온 멤버는 null
export type BandMember = Member & { session: Session | null }
export type Account = { accountId: number; nickname: string | null }
// token: 이 기기가 다른 멤버로 바뀌었을 때만 온다 (FR-22.2)
export type Linked = Member & { token: string | null }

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
  if (res.status === 204) return undefined as T
  return res.json()
}

export const createBand = (name: string) =>
  request<Band>('/api/bands', { method: 'POST', body: JSON.stringify({ name }) })

export const getBand = (code: string) => request<Band>(`/api/bands/${encodeURIComponent(code)}`)

export const joinBand = (code: string, nickname: string, session: Session) =>
  request<Joined>(`/api/bands/${encodeURIComponent(code)}/members`, {
    method: 'POST',
    body: JSON.stringify({ nickname, session }),
  })

// FR-24: 입장한 순서
export const getMembers = (code: string, token: string) =>
  request<BandMember[]>(`/api/bands/${encodeURIComponent(code)}/members`, { headers: { 'X-Member-Token': token } })

export const getMe = (code: string, token: string) =>
  request<Member>(`/api/bands/${encodeURIComponent(code)}/members/me`, {
    headers: { 'X-Member-Token': token },
  })

// FR-20~23: 카카오 로그인. 세션은 HttpOnly 쿠키라서 로그인 여부는 서버에 물어본다
export const getAuthMe = async (): Promise<Account | null> => {
  try {
    return await request<Account>('/api/auth/me')
  } catch (err) {
    if (err instanceof ApiError && err.status === 401) return null
    throw err
  }
}

export const logout = () => request<void>('/api/auth/logout', { method: 'POST' })

export const withdraw = () => request<void>('/api/auth/me', { method: 'DELETE' })

export const linkAccount = (code: string, token: string) =>
  request<Linked>(`/api/bands/${encodeURIComponent(code)}/members/me/account`, {
    method: 'POST',
    headers: { 'X-Member-Token': token },
  })

// 카카오 로그인이 끝나면 돌아올 곳. 이 표시가 붙어 돌아오면 멤버와 계정을 연결한다 (FR-22)
export const KAKAO_LOGIN_FLAG = 'kakaoLogin'

/** returnTo: 로그인 후 돌아올 이 사이트 안의 경로. 연결 표시(?kakaoLogin=1)를 붙여 보낸다 */
export const kakaoLoginUrl = (returnTo: string) => {
  const back = new URL(returnTo, location.origin)
  back.searchParams.set(KAKAO_LOGIN_FLAG, '1')
  return `/api/auth/kakao/login?returnTo=${encodeURIComponent(back.pathname + back.search)}`
}

// FR-4: 기기에 밴드별 멤버 토큰을 저장한다
const tokenKey = (code: string) => `bandmanager.member.${code}`
export const loadToken = (code: string) => localStorage.getItem(tokenKey(code))
export const saveToken = (code: string, token: string) => localStorage.setItem(tokenKey(code), token)
export const clearToken = (code: string) => localStorage.removeItem(tokenKey(code))

// FR-4: 첫 화면(/)을 열어도 마지막으로 연 밴드 홈으로 바로 가게 기억해 둔다
const LAST_BAND_KEY = 'bandmanager.lastBand'
export const loadLastBand = () => localStorage.getItem(LAST_BAND_KEY)
export const saveLastBand = (code: string) => localStorage.setItem(LAST_BAND_KEY, code)

export const inviteUrl = (code: string) => `${location.origin}/b/${code}`

// FR-5: 곡 검색·후보곡. 영상 제목·썸네일은 YouTube에서 그때그때 받아온 값이다 (NFR-17)
export type YoutubeVideo = { videoId: string; title: string; channelTitle: string; thumbnailUrl: string | null }
export type SongStatus = 'CANDIDATE' | 'SELECTED'
export type Song = {
  id: number
  videoId: string
  title: string
  artist: string
  status: SongStatus
  videoTitle: string | null
  thumbnailUrl: string | null
  voteCount: number
  myVote: boolean
}

const bandPath = (code: string) => `/api/bands/${encodeURIComponent(code)}`

export const searchYoutube = (code: string, token: string, q: string) =>
  request<YoutubeVideo[]>(`${bandPath(code)}/youtube-search?q=${encodeURIComponent(q)}`, {
    headers: { 'X-Member-Token': token },
  })

// 합주곡·후보곡을 한 번에 받는다. 득표순, 같으면 먼저 추가된 곡이 위 (FR-10)
export const getSongs = (code: string, token: string) =>
  request<Song[]>(`${bandPath(code)}/songs`, { headers: { 'X-Member-Token': token } })

// FR-8
export const voteSong = (code: string, token: string, songId: number, vote: boolean) =>
  request<void>(`${bandPath(code)}/songs/${songId}/vote`, {
    method: vote ? 'PUT' : 'DELETE',
    headers: { 'X-Member-Token': token },
  })

// FR-9
export const selectSong = (code: string, token: string, songId: number) =>
  request<void>(`${bandPath(code)}/songs/${songId}`, {
    method: 'PATCH',
    headers: { 'X-Member-Token': token },
    body: JSON.stringify({ status: 'SELECTED' }),
  })

export const addSong = (code: string, token: string, song: { videoId: string; title: string; artist: string }) =>
  request<Song>(`${bandPath(code)}/songs`, {
    method: 'POST',
    headers: { 'X-Member-Token': token },
    body: JSON.stringify(song),
  })

// FR-11~16: 합주 기록. take는 같은 날 녹음이 2개 이상일 때만 온다 (FR-13.2)
export type RecordingType = 'AUDIO' | 'VIDEO_LINK'
export type Recording = {
  id: number
  type: RecordingType
  take: number | null
  place: string | null
  uploader: string | null
  videoUrl: string | null
  deletable: boolean
  createdAt: string
}
export type RecordingGroup = { rehearsalDate: string; recordings: Recording[] }

// NFR-3: 서버와 같은 기준. 올리기 전에 먼저 걸러서 100MB를 보내 놓고 거부당하지 않게 한다
export const RECORDING_EXTENSIONS = ['m4a', 'mp3', 'aac']
export const MAX_RECORDING_BYTES = 100 * 1024 * 1024

export const getRecordings = (code: string, token: string, songId: number) =>
  request<RecordingGroup[]>(`${bandPath(code)}/songs/${songId}/recordings`, { headers: { 'X-Member-Token': token } })

export const getPlayUrl = (code: string, token: string, recordingId: number) =>
  request<{ url: string }>(`${bandPath(code)}/recordings/${recordingId}/play-url`, {
    headers: { 'X-Member-Token': token },
  })

export const deleteRecording = (code: string, token: string, recordingId: number) =>
  request<void>(`${bandPath(code)}/recordings/${recordingId}`, {
    method: 'DELETE',
    headers: { 'X-Member-Token': token },
  })

// FR-17~19: 녹음의 재생 위치(초)에 다는 댓글. mine이면 지울 수 있다
export type Comment = { id: number; seconds: number; content: string; nickname: string; mine: boolean; createdAt: string }
export const MAX_COMMENT = 200

export const getComments = (code: string, token: string, recordingId: number) =>
  request<Comment[]>(`${bandPath(code)}/recordings/${recordingId}/comments`, { headers: { 'X-Member-Token': token } })

export const writeComment = (code: string, token: string, recordingId: number, content: string, seconds: number) =>
  request<{ id: number }>(`${bandPath(code)}/recordings/${recordingId}/comments`, {
    method: 'POST',
    headers: { 'X-Member-Token': token },
    body: JSON.stringify({ content, seconds }),
  })

export const deleteComment = (code: string, token: string, commentId: number) =>
  request<void>(`${bandPath(code)}/comments/${commentId}`, {
    method: 'DELETE',
    headers: { 'X-Member-Token': token },
  })

// FR-14: 밴드 홈의 최근 녹음. uploader는 멤버를 못 찾으면 null
export type RecentRecording = {
  id: number
  songId: number
  songTitle: string
  rehearsalDate: string
  uploader: string | null
  lastComment: { nickname: string; content: string; seconds: number } | null
}

export const getRecentRecordings = (code: string, token: string) =>
  request<RecentRecording[]>(`${bandPath(code)}/recordings/recent`, { headers: { 'X-Member-Token': token } })

export const addVideoLink = (
  code: string,
  token: string,
  songId: number,
  link: { url: string; rehearsalDate: string; place: string },
) =>
  request<{ id: number }>(`${bandPath(code)}/songs/${songId}/video-links`, {
    method: 'POST',
    headers: { 'X-Member-Token': token },
    body: JSON.stringify(link),
  })

/** FR-11: 진행률을 받으려고 fetch 대신 XMLHttpRequest로 올린다 */
export function uploadRecording(
  code: string,
  token: string,
  songId: number,
  recording: { file: File; rehearsalDate: string; place: string },
  onProgress: (ratio: number) => void,
): Promise<void> {
  const form = new FormData()
  form.append('file', recording.file)
  form.append('rehearsalDate', recording.rehearsalDate)
  form.append('place', recording.place)
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest()
    xhr.open('POST', `${bandPath(code)}/songs/${songId}/recordings`)
    xhr.setRequestHeader('X-Member-Token', token)
    xhr.upload.onprogress = (e) => {
      if (e.lengthComputable) onProgress(e.loaded / e.total)
    }
    xhr.onload = () => {
      if (xhr.status >= 200 && xhr.status < 300) return resolve()
      let detail: string | undefined
      try {
        detail = JSON.parse(xhr.responseText)?.detail
      } catch {
        // 오류 본문이 JSON이 아니면 기본 문구
      }
      if (xhr.status === 413) detail = '100MB 이하 파일만 올릴 수 있어요'
      reject(new ApiError(xhr.status, detail ?? '잠시 후 다시 시도해 주세요'))
    }
    xhr.onerror = () => reject(new ApiError(0, '올리지 못했어요. 인터넷 연결을 확인해 주세요'))
    xhr.send(form)
  })
}
