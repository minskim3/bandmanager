import { useState, type FormEvent } from 'react'
import { Navigate, useNavigate, useParams } from 'react-router'
import { addSong, loadToken, searchYoutube, type YoutubeVideo } from '../api'
import Thumbnail from '../components/Thumbnail'
import TopBar from '../components/TopBar'

const MAX_TITLE = 100
const MAX_ARTIST = 50

const messageOf = (err: unknown) => (err instanceof Error ? err.message : '잠시 후 다시 시도해 주세요')

// FR-5: 아티스트·곡 제목 입력 → "아티스트 제목"으로 유튜브 검색 → 영상 고르기 → 후보곡 추가
export default function AddSongPage() {
  const { code = '' } = useParams()
  const token = loadToken(code)
  const [artist, setArtist] = useState('')
  const [title, setTitle] = useState('')
  const [results, setResults] = useState<YoutubeVideo[] | null>(null)
  const [selected, setSelected] = useState<YoutubeVideo | null>(null)
  const [error, setError] = useState('')
  const [searching, setSearching] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const navigate = useNavigate()
  const trimmedArtist = artist.trim()
  const trimmedTitle = title.trim()
  const filled = trimmedArtist !== '' && trimmedTitle !== ''

  if (!token) return <Navigate to={`/b/${code}`} replace />
  const memberToken = token

  // FR-5.1: 검색 버튼(또는 Enter)을 눌렀을 때만 검색한다. FR-5.6: 아티스트·곡 제목이 모두 있어야 보낸다
  async function search(e: FormEvent) {
    e.preventDefault()
    if (!filled) return
    setSearching(true)
    setError('')
    setSelected(null)
    try {
      setResults(await searchYoutube(code, memberToken, `${trimmedArtist} ${trimmedTitle}`))
    } catch (err) {
      setError(messageOf(err))
    } finally {
      setSearching(false)
    }
  }

  // FR-5.4: 멤버가 입력한 곡 제목·아티스트만 저장한다. 영상 제목은 쓰지 않는다 (NFR-17)
  async function submit() {
    if (!selected || !filled) return
    setSubmitting(true)
    setError('')
    try {
      await addSong(code, memberToken, { videoId: selected.videoId, title: trimmedTitle, artist: trimmedArtist })
      navigate(`/b/${code}`)
    } catch (err) {
      setError(messageOf(err))
      setSubmitting(false)
    }
  }

  return (
    <main className="page">
      <TopBar title="곡 추가" onBack={() => navigate(`/b/${code}`)} />
      <form className="song-input" onSubmit={search}>
        <label className="field">
          아티스트
          <input
            value={artist}
            onChange={(e) => setArtist(e.target.value)}
            maxLength={MAX_ARTIST}
            placeholder="예: 혁오"
            autoFocus
          />
        </label>
        <div className="field">
          <label htmlFor="song-title">곡 제목</label>
          <div className="search-row">
            <input
              id="song-title"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              maxLength={MAX_TITLE}
              placeholder="예: TOMBOY"
              enterKeyHint="search"
            />
            <button type="submit" className="secondary" disabled={!filled || searching}>
              검색
            </button>
          </div>
        </div>
      </form>
      {error && <p className="error">{error}</p>}
      {results && results.length === 0 && <p className="sub">검색 결과가 없어요.</p>}
      {results && results.length > 0 && (
        <>
          <section className="field">
            <span className="source-label">YouTube 검색 결과 · 들을 영상을 골라 주세요</span>
            <ul className="song-list">
              {results.map((video) => (
                <li key={video.videoId}>
                  <button
                    type="button"
                    className="song-row song-pick"
                    aria-pressed={selected?.videoId === video.videoId}
                    onClick={() => setSelected(video)}
                  >
                    <Thumbnail url={video.thumbnailUrl} />
                    <span className="song-text">
                      <span className="song-title">{video.title}</span>
                      <span className="song-meta">{video.channelTitle}</span>
                    </span>
                  </button>
                </li>
              ))}
            </ul>
          </section>
          <div className="bottom-cta">
            <button type="button" className="primary" onClick={submit} disabled={!selected || !filled || submitting}>
              추가하기
            </button>
          </div>
        </>
      )}
    </main>
  )
}
