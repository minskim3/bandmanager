import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { createBand, type Band } from '../api'
import InviteLink from '../components/InviteLink'

const MAX_NAME = 20

// FR-1, FR-2
export default function CreateBandPage() {
  const [name, setName] = useState('')
  const [band, setBand] = useState<Band | null>(null)
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const navigate = useNavigate()
  const trimmed = name.trim()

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

  return (
    <form className="page entry" onSubmit={submit}>
      <div>
        <h1 className="entry-logo">RIFF</h1>
        <p className="entry-tagline">합주는 짧게, 기록은 오래</p>
      </div>
      <label className="field">
        새 밴드 이름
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
