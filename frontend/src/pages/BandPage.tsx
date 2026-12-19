import { useEffect, useState, type FormEvent } from 'react'
import { useNavigate, useParams } from 'react-router'
import {
  ApiError,
  clearToken,
  getBand,
  getMe,
  getMembers,
  joinBand,
  loadToken,
  loginPath,
  saveToken,
  SESSIONS,
  type Band,
  type BandMember,
  type Member,
  type Session,
} from '../api'
import AccountSection from '../components/AccountSection'
import RecentRecordings from '../components/RecentRecordings'
import SessionIcon from '../components/SessionIcon'
import SongTabs from '../components/SongTabs'
import InviteLink from '../components/InviteLink'

const MAX_NICKNAME = 12

type State =
  | { kind: 'loading' }
  | { kind: 'notFound' }
  | { kind: 'error'; message: string }
  | { kind: 'join'; band: Band }
  | { kind: 'home'; band: Band; me: Member }

// FR-3: 닉네임 입장, FR-4: 저장된 토큰이 있으면 바로 밴드 홈
export default function BandPage() {
  const { code = '' } = useParams()
  const [state, setState] = useState<State>({ kind: 'loading' })

  useEffect(() => {
    let cancelled = false
    async function load() {
      try {
        const band = await getBand(code)
        const token = loadToken(code)
        let me: Member | null = null
        if (token) {
          try {
            me = await getMe(code, token)
          } catch (err) {
            if (!(err instanceof ApiError && err.status === 401)) throw err
            clearToken(code)
          }
        }
        if (!cancelled) setState(me ? { kind: 'home', band, me } : { kind: 'join', band })
      } catch (err) {
        if (cancelled) return
        if (err instanceof ApiError && err.status === 404) setState({ kind: 'notFound' })
        else setState({ kind: 'error', message: err instanceof Error ? err.message : '잠시 후 다시 시도해 주세요' })
      }
    }
    load()
    return () => {
      cancelled = true
    }
  }, [code])

  if (state.kind === 'loading') return null
  if (state.kind === 'notFound') {
    return (
      <main className="page">
        <h1>밴드를 찾을 수 없어요</h1>
        <p className="sub">초대 링크를 다시 확인해 주세요.</p>
      </main>
    )
  }
  if (state.kind === 'error') {
    return (
      <main className="page">
        <h1>밴드를 불러오지 못했어요</h1>
        <p className="sub">{state.message}</p>
        <button type="button" className="secondary" onClick={() => location.reload()}>
          다시 시도
        </button>
      </main>
    )
  }
  if (state.kind === 'join') {
    return <JoinForm band={state.band} onJoined={(me) => setState({ kind: 'home', band: state.band, me })} />
  }
  return <Home band={state.band} me={state.me} onMemberChange={(me) => setState({ ...state, me })} />
}

// FR-10: 첫 화면에 합주곡/후보곡이 바로 보이게. 초대 링크(FR-2)는 맨 위 "초대" 버튼으로, 계정은 맨 아래로
function Home({ band, me, onMemberChange }: { band: Band; me: Member; onMemberChange: (me: Member) => void }) {
  const [inviting, setInviting] = useState(false)
  // null: 아직 확인 중. 확인 전에는 로그인 버튼을 보이지 않는다
  const [loggedIn, setLoggedIn] = useState<boolean | null>(null)
  const [members, setMembers] = useState<BandMember[] | null>(null)
  const navigate = useNavigate()

  useEffect(() => {
    let cancelled = false
    // 멤버 목록을 못 받아도 홈은 그대로 쓸 수 있게, 실패하면 목록만 숨긴다
    getMembers(band.code, loadToken(band.code) ?? '')
      .then((list) => !cancelled && setMembers(list))
      .catch(() => {})
    return () => {
      cancelled = true
    }
    // 멤버가 바뀌면(FR-22.2 토큰 교체) 다시 받는다
  }, [band.code, me.memberId])

  return (
    <main className="page">
      <header className="home-bar">
        <div className="home-title">
          <h1>{band.name}</h1>
          {members && <p className="sub">멤버 {members.length}명</p>}
        </div>
        <div className="home-actions">
          {/* FR-21: 로그인 안 했으면 오른쪽 위에서 바로 로그인할 수 있다. 끝나면 밴드 홈으로 돌아와 멤버와 연결한다 (FR-22) */}
          {loggedIn === false && (
            <button type="button" className="secondary" onClick={() => navigate(loginPath(`/b/${band.code}`))}>
              로그인
            </button>
          )}
          <button type="button" className="secondary" aria-expanded={inviting} onClick={() => setInviting(!inviting)}>
            {inviting ? '닫기' : '초대'}
          </button>
        </div>
      </header>
      {/* FR-24: 이 밴드의 멤버. 나를 구분해 보여준다 */}
      {members && (
        <ul className="member-list" aria-label="멤버">
          {members.map((member) => {
            const isMe = member.memberId === me.memberId
            return (
              <li key={member.memberId} className="member">
                {/* 세션이 없는 예전 멤버는 닉네임 첫 글자 */}
                <span className={`avatar ${member.session ? `session-${member.session.toLowerCase()}` : ''}`} aria-hidden="true">
                  {member.session ? <SessionIcon session={member.session} size={22} /> : Array.from(member.nickname)[0]}
                  {isMe && <span className="me-badge">나</span>}
                </span>
                <span className="member-name">
                  {member.nickname}
                  {isMe && <span className="visually-hidden"> (나)</span>}
                </span>
                {member.session && <span className="member-session">{sessionLabel(member.session)}</span>}
              </li>
            )
          })}
        </ul>
      )}
      {inviting && (
        <section className="field">
          링크를 보내면 멤버가 닉네임과 세션만 정하고 들어와요
          <InviteLink code={band.code} />
        </section>
      )}
      <RecentRecordings code={band.code} />
      <div className="divider" />
      <SongTabs code={band.code} />
      <AccountSection code={band.code} onMemberChange={onMemberChange} onLoggedInChange={setLoggedIn} />
      <div className="bottom-cta">
        <button type="button" className="primary" onClick={() => navigate(`/b/${band.code}/songs/new`)}>
          곡 추가
        </button>
      </div>
    </main>
  )
}

function sessionLabel(session: Session) {
  return SESSIONS.find((option) => option.value === session)?.label ?? ''
}

function JoinForm({ band, onJoined }: { band: Band; onJoined: (me: Member) => void }) {
  const [nickname, setNickname] = useState('')
  const [session, setSession] = useState<Session | null>(null)
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const trimmed = nickname.trim()

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (!session) return
    setSubmitting(true)
    setError('')
    try {
      const joined = await joinBand(band.code, trimmed, session)
      saveToken(band.code, joined.token)
      onJoined({ memberId: joined.memberId, nickname: joined.nickname })
    } catch (err) {
      setError(err instanceof Error ? err.message : '잠시 후 다시 시도해 주세요')
      setSubmitting(false)
    }
  }

  return (
    <form className="page" onSubmit={submit}>
      <div>
        <h1>{band.name}</h1>
        <p className="sub">닉네임과 맡은 세션을 정해 주세요. 가입은 필요 없어요.</p>
      </div>
      <label className="field">
        닉네임
        <input
          value={nickname}
          onChange={(e) => setNickname(e.target.value)}
          maxLength={MAX_NICKNAME}
          placeholder="예: 민서"
          autoFocus
        />
      </label>
      <fieldset className="field session-picker">
        <legend>세션</legend>
        <div className="session-options">
          {SESSIONS.map((option) => (
            <label key={option.value} className="session-option">
              <input
                type="radio"
                name="session"
                value={option.value}
                checked={session === option.value}
                onChange={() => setSession(option.value)}
              />
              <SessionIcon session={option.value} size={22} />
              {option.label}
            </label>
          ))}
        </div>
      </fieldset>
      {error && <p className="error">{error}</p>}
      <div className="bottom-cta">
        <button type="submit" className="primary" disabled={!trimmed || !session || submitting}>
          입장하기
        </button>
      </div>
    </form>
  )
}
