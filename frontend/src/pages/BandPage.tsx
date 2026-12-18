import { useEffect, useState, type FormEvent } from 'react'
import { useNavigate, useParams } from 'react-router'
import {
  ApiError,
  clearToken,
  getBand,
  getMe,
  joinBand,
  loadToken,
  saveToken,
  type Band,
  type Member,
} from '../api'
import AccountSection from '../components/AccountSection'
import CandidateSongs from '../components/CandidateSongs'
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
  const navigate = useNavigate()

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
  return (
    <main className="page">
      <div>
        <h1>{state.band.name}</h1>
        <p className="sub">{state.me.nickname}(으)로 들어왔어요</p>
      </div>
      <div className="divider" />
      <CandidateSongs code={state.band.code} />
      <div className="divider" />
      <section className="field">
        멤버 초대
        <InviteLink code={state.band.code} />
      </section>
      <AccountSection code={state.band.code} onMemberChange={(me) => setState({ ...state, me })} />
      <div className="bottom-cta">
        <button type="button" className="primary" onClick={() => navigate(`/b/${state.band.code}/songs/new`)}>
          곡 추가
        </button>
      </div>
    </main>
  )
}

function JoinForm({ band, onJoined }: { band: Band; onJoined: (me: Member) => void }) {
  const [nickname, setNickname] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const trimmed = nickname.trim()

  async function submit(e: FormEvent) {
    e.preventDefault()
    setSubmitting(true)
    setError('')
    try {
      const joined = await joinBand(band.code, trimmed)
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
        <p className="sub">밴드에서 쓸 닉네임을 정해 주세요. 가입은 필요 없어요.</p>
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
      {error && <p className="error">{error}</p>}
      <div className="bottom-cta">
        <button type="submit" className="primary" disabled={!trimmed || submitting}>
          입장하기
        </button>
      </div>
    </form>
  )
}
