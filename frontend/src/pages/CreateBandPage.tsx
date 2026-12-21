import { useState, type FormEvent } from 'react'
import { Navigate, useLocation, useNavigate } from 'react-router'
import { createBand, loadLastBand, loadToken, type Band } from '../api'
import InviteLink from '../components/InviteLink'
import Mascot from '../components/Mascot'
import TopBar from '../components/TopBar'

const MAX_NAME = 20

/** 밴드 홈의 "새 밴드 만들기"에서 왔다는 표시. 이때는 마지막 밴드로 돌려보내지 않는다 */
export type CreateBandState = { create: true }

// FR-1, FR-2: 첫 화면(로고·마스코트) → 밴드 이름 입력 → 초대 링크
export default function CreateBandPage() {
  const location = useLocation()
  const [started, setStarted] = useState(false)
  const [inviteHelp, setInviteHelp] = useState(false)
  const [name, setName] = useState('')
  const [band, setBand] = useState<Band | null>(null)
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const navigate = useNavigate()
  const trimmed = name.trim()

  // FR-4: 이 기기로 들어간 밴드가 있으면 첫 화면 대신 그 밴드 홈으로
  const lastBand = loadLastBand()
  const wantsNew = (location.state as CreateBandState | null)?.create === true
  if (!band && !wantsNew && lastBand && loadToken(lastBand)) return <Navigate to={`/b/${lastBand}`} replace />

  async function submit(e: FormEvent) {
    e.preventDefault()
    setSubmitting(true)
    setError('')
    try {
      setBand(await createBand(trimmed))
    } catch (err) {
      setError(err instanceof Error ? err.message : '잠시 후 다시 시도해 주세요')
    } finally {
      setSubmitting(false)
    }
  }

  if (band) {
    return (
      <main className="page entry">
        <p className="entry-logo small" aria-hidden="true">RIFF</p>
        <h1>{band.name} 밴드를 만들었어요</h1>
        <p className="sub">이 링크를 단톡방에 보내면 멤버들이 닉네임만 입력하고 들어와요.</p>
        <InviteLink code={band.code} />
        <div className="bottom-cta">
          <button type="button" className="primary" onClick={() => navigate(`/b/${band.code}`)}>
            내 닉네임 정하고 입장하기
          </button>
        </div>
      </main>
    )
  }

  if (!started) {
    return (
      <main className="page entry">
        <div className="entry-hero">
          <h1 className="entry-logo">RIFF</h1>
          <Mascot />
          <p className="entry-tagline">
            합주는 짧게,
            <br />
            기록은 오래
          </p>
        </div>
        <div className="bottom-cta">
          {/* 초대 코드 입력 기능은 없다. 초대는 링크로만 받는다 (FR-2) */}
          {inviteHelp && <p className="sub entry-help">단톡방에 온 초대 링크를 누르면 바로 그 밴드 입장 화면이 열려요.</p>}
          <div className="entry-actions">
            <button type="button" className="secondary" onClick={() => setStarted(true)}>
              밴드 만들기
            </button>
            <button type="button" className="secondary" aria-expanded={inviteHelp} onClick={() => setInviteHelp(!inviteHelp)}>
              초대로 입장
            </button>
          </div>
        </div>
      </main>
    )
  }

  return (
    <form className="page entry" onSubmit={submit}>
      <TopBar title="밴드 만들기" onBack={() => setStarted(false)} />
      <label className="field">
        밴드 이름
        <input
          value={name}
          onChange={(e) => setName(e.target.value)}
          maxLength={MAX_NAME}
          placeholder="예: 주말밴드"
          autoFocus
        />
      </label>
      {error && <p className="error">{error}</p>}
      <div className="bottom-cta">
        <button type="submit" className="primary" disabled={!trimmed || submitting}>
          만들기
        </button>
      </div>
    </form>
  )
}
