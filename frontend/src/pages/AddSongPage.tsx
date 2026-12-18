import { useState, type FormEvent } from 'react'
import { Navigate, useNavigate, useParams } from 'react-router'
import { addSong, loadToken, searchYoutube, type YoutubeVideo } from '../api'
import Thumbnail from '../components/Thumbnail'
import TopBar from '../components/TopBar'

const MAX_TITLE = 100
const MAX_ARTIST = 50

const messageOf = (err: unknown) => (err instanceof Error ? err.message : '잠시 후 다시 시도해 주세요')

// FR-5: 유튜브 검색 → 영상 고르기 → 곡 제목·아티스트 직접 입력 → 후보곡 추가
export default function AddSongPage() {
  const { code = '' } = useParams()
  const token = loadToken(code)
  const [selected, setSelected] = useState<YoutubeVideo | null>(null)

  if (!token) return <Navigate to={`/b/${code}`} replace />
  // 영상을 고른 뒤에도 검색 화면을 숨기기만 한다. 돌아왔을 때 검색 결과가 남아 있어야 한도(하루 100회)를 다시 쓰지 않는다
  return (
    <>
      <div hidden={selected !== null}>
        <SearchView code={code} token={token} onSelect={setSelected} />
      </div>
      {selected && <SongForm code={code} token={token} video={selected} onBack={() => setSelected(null)} />}
    </>
  )
}

function SearchView({
  code,
  token,
  onSelect,
}: {
  code: string
  token: string
  onSelect: (video: YoutubeVideo) => void
}) {
  const [query, setQuery] = useState('')
  const [results, setResults] = useState<YoutubeVideo[] | null>(null)
  const [error, setError] = useState('')
  const [searching, setSearching] = useState(false)
  const navigate = useNavigate()
  const trimmed = query.trim()

  // FR-5.1: 검색 버튼(또는 Enter)을 눌렀을 때만 검색한다. FR-5.6: 빈 검색어는 보내지 않는다
  async function search(e: FormEvent) {
    e.preventDefault()
    if (!trimmed) return
    setSearching(true)
    setError('')
    try {
      setResults(await searchYoutube(code, token, trimmed))
    } catch (err) {
      setError(messageOf(err))
    } finally {
      setSearching(false)
    }
  }

  return (
    <main className="page">
      <TopBar title="곡 추가" onBack={() => navigate(`/b/${code}`)} />
      <form className="field" onSubmit={search}>
        <div className="search-row">
          <input
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="곡 제목이나 가수"
            enterKeyHint="search"
            autoFocus
          />
          <button type="submit" className="secondary" disabled={!trimmed || searching}>
            검색
          </button>
        </div>
      </form>
      {error && <p className="error">{error}</p>}
      {results && results.length === 0 && <p className="sub">검색 결과가 없어요.</p>}
      {results && results.length > 0 && (
        <section className="field">
          <span className="source-label">YouTube 검색 결과</span>
          <ul className="song-list">
            {results.map((video) => (
              <li key={video.videoId}>
                <button type="button" className="song-row song-pick" onClick={() => onSelect(video)}>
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
      )}
    </main>
  )
}

function SongForm({
  code,
  token,
  video,
  onBack,
}: {
  code: string
  token: string
  video: YoutubeVideo
  onBack: () => void
}) {
  // FR-5.4: 영상 제목으로 미리 채우지 않는다. 멤버가 직접 입력한 값만 저장한다 (NFR-17)
  const [title, setTitle] = useState('')
  const [artist, setArtist] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const navigate = useNavigate()

  async function submit(e: FormEvent) {
    e.preventDefault()
    setSubmitting(true)
    setError('')
    try {
      await addSong(code, token, { videoId: video.videoId, title: title.trim(), artist: artist.trim() })
      navigate(`/b/${code}`)
    } catch (err) {
      setError(messageOf(err))
      setSubmitting(false)
    }
  }

  return (
    <form className="page" onSubmit={submit}>
      {/* 뒤로가면 검색 결과로 돌아간다 */}
      <TopBar title="곡 정보 입력" onBack={onBack} />
      <div className="field">
        <span className="source-label">고른 영상 · YouTube</span>
        <div className="song-row">
          <Thumbnail url={video.thumbnailUrl} />
          <span className="song-text">
            <span className="song-title">{video.title}</span>
            <span className="song-meta">{video.channelTitle}</span>
          </span>
        </div>
        <button type="button" className="secondary" onClick={onBack}>
          다른 영상 고르기
        </button>
      </div>
      <label className="field">
        곡 제목
        <input value={title} onChange={(e) => setTitle(e.target.value)} maxLength={MAX_TITLE} placeholder="예: TOMBOY" />
      </label>
      <label className="field">
        아티스트
        <input value={artist} onChange={(e) => setArtist(e.target.value)} maxLength={MAX_ARTIST} placeholder="예: 혁오" />
      </label>
      {error && <p className="error">{error}</p>}
      <div className="bottom-cta">
        <button type="submit" className="primary" disabled={!title.trim() || !artist.trim() || submitting}>
          추가하기
        </button>
      </div>
    </form>
  )
}
