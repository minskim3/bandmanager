import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Navigate, useNavigate, useParams, useSearchParams } from 'react-router'
import {
  ApiError,
  addVideoLink,
  deleteRecording,
  getAuthMe,
  getComments,
  getPlayUrl,
  getRecordings,
  getSongs,
  KAKAO_LOGIN_FLAG,
  kakaoLoginUrl,
  loadToken,
  MAX_RECORDING_BYTES,
  RECORDING_EXTENSIONS,
  uploadRecording,
  type Comment,
  type Recording,
  type RecordingGroup,
  type Song,
} from '../api'
import AudioPlayer, { type AudioPlayerHandle } from '../components/AudioPlayer'
import CommentPanel from '../components/CommentPanel'
import TopBar from '../components/TopBar'
import { linkKakaoAccount } from '../kakaoLink'

type FormKind = 'audio' | 'video'
// 로그인에서 돌아왔을 때 열어 줄 양식 (FR-21)
const UPLOAD_PARAM = 'upload'
// 밴드 홈의 최근 녹음에서 들어오면 그 녹음을 바로 연다 (FR-14)
export const PLAY_PARAM = 'play'
const MAX_PLACE = 50

const messageOf = (err: unknown) => (err instanceof Error ? err.message : '잠시 후 다시 시도해 주세요')

const today = () => {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
}

const dateLabel = (isoDate: string) => {
  const [y, m, d] = isoDate.split('-').map(Number)
  const day = '일월화수목금토'[new Date(y, m - 1, d).getDay()]
  return `${m}월 ${d}일 (${day})`
}

const recordingLabel = (recording: Recording) =>
  recording.type === 'VIDEO_LINK' ? '영상' : recording.take ? `테이크 ${recording.take}` : '녹음'

// FR-11~16: 합주곡 하나의 합주 기록
export default function SongPage() {
  const { code = '', songId = '' } = useParams()
  if (!loadToken(code)) return <Navigate to={`/b/${code}`} replace />
  return <SongRecords code={code} songId={Number(songId)} />
}

function SongRecords({ code, songId }: { code: string; songId: number }) {
  const navigate = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  const [song, setSong] = useState<Song | null | undefined>(undefined)
  const [groups, setGroups] = useState<RecordingGroup[] | null>(null)
  const [error, setError] = useState('')
  const [form, setForm] = useState<FormKind | null>(null)
  const [opening, setOpening] = useState(false)
  const [playing, setPlaying] = useState<{ id: number; url: string; label: string } | null>(null)
  const [comments, setComments] = useState<Comment[]>([])
  const [current, setCurrent] = useState(0)
  const playerRef = useRef<AudioPlayerHandle>(null)
  // 마지막으로 누른 녹음. 늦게 도착한 다른 녹음의 응답은 버린다
  const activeRecording = useRef<number | null>(null)
  // 계정 연결로 이 기기의 토큰이 바뀔 수 있어서 (FR-22.2) 쓸 때마다 다시 읽는다
  const token = () => loadToken(code) ?? ''

  async function reload() {
    setGroups(await getRecordings(code, token(), songId))
  }

  useEffect(() => {
    let cancelled = false
    const returnedFromLogin = searchParams.get(KAKAO_LOGIN_FLAG) === '1'
    const requested = searchParams.get(UPLOAD_PARAM)
    const playRequested = Number(searchParams.get(PLAY_PARAM)) || null
    if (returnedFromLogin || requested || playRequested) {
      // 새로고침해도 다시 연결하거나 양식을 열지 않도록 표시를 지운다
      setSearchParams(
        (params) => {
          params.delete(KAKAO_LOGIN_FLAG)
          params.delete(UPLOAD_PARAM)
          params.delete(PLAY_PARAM)
          return params
        },
        { replace: true },
      )
    }
    async function load() {
      try {
        const songs = await getSongs(code, token())
        if (cancelled) return
        setSong(songs.find((s) => s.id === songId) ?? null)
        const recordings = await getRecordings(code, token(), songId)
        if (cancelled) return
        setGroups(recordings)
        const toPlay = recordings.flatMap((group) => group.recordings).find((r) => r.id === playRequested)
        if (toPlay?.type === 'AUDIO') await play(toPlay)
        // FR-21: 로그인이 끝나면 업로드 화면으로 돌아온다
        if (returnedFromLogin && (requested === 'audio' || requested === 'video') && (await getAuthMe())) {
          await linkKakaoAccount(code)
          if (!cancelled) setForm(requested)
        }
      } catch (err) {
        if (!cancelled) setError(messageOf(err))
      }
    }
    load()
    return () => {
      cancelled = true
    }
    // 들어올 때 한 번만 불러온다
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [code, songId])

  // FR-21: 로그인하고 돌아오면 이 화면으로 온다. kind가 있으면 그 양식을 다시 연다
  function goLogin(kind?: FormKind) {
    location.href = kakaoLoginUrl(`/b/${code}/songs/${songId}${kind ? `?${UPLOAD_PARAM}=${kind}` : ''}`)
  }

  // FR-21: 올리기를 누른 순간 로그인을 요구한다. 로그인돼 있으면 이 기기의 멤버와 연결한 뒤 양식을 연다 (FR-22)
  async function open(kind: FormKind) {
    setOpening(true)
    setError('')
    try {
      if (!(await getAuthMe())) return goLogin(kind)
      await linkKakaoAccount(code)
      setForm(kind)
    } catch (err) {
      setError(messageOf(err))
    } finally {
      setOpening(false)
    }
  }

  async function play(recording: Recording) {
    setError('')
    activeRecording.current = recording.id
    try {
      const [{ url }, loaded] = await Promise.all([
        getPlayUrl(code, token(), recording.id),
        getComments(code, token(), recording.id),
      ])
      if (activeRecording.current !== recording.id) return
      setCurrent(0)
      setComments(loaded)
      setPlaying({ id: recording.id, url, label: recordingLabel(recording) })
    } catch (err) {
      if (activeRecording.current === recording.id) setError(messageOf(err))
    }
  }

  function stop() {
    activeRecording.current = null
    setPlaying(null)
  }

  async function reloadComments(recordingId: number) {
    const loaded = await getComments(code, token(), recordingId)
    if (activeRecording.current === recordingId) setComments(loaded)
  }

  async function remove(recording: Recording) {
    try {
      await deleteRecording(code, token(), recording.id)
    } catch (err) {
      // 로그인 세션은 브라우저를 닫으면 끝난다. 다시 로그인하게 보낸다
      if (err instanceof ApiError && err.status === 401) return goLogin()
      throw err
    }
    if (playing?.id === recording.id) stop()
    await reload()
  }

  function goHome() {
    navigate(`/b/${code}`)
  }

  if (song === null) {
    return (
      <main className="page">
        <TopBar title="곡을 찾을 수 없어요" onBack={goHome} />
      </main>
    )
  }

  const selected = song?.status === 'SELECTED'
  return (
    <main className="page">
      {playing && (
        <AudioPlayer
          key={playing.id}
          ref={playerRef}
          url={playing.url}
          label={playing.label}
          markers={comments.map((comment) => comment.seconds)}
          onTimeChange={setCurrent}
          onClose={stop}
        />
      )}
      <div>
        <TopBar title={song?.title ?? ''} onBack={goHome} />
        <p className="sub">{song?.artist ?? ''}</p>
      </div>
      {error && <p className="error">{error}</p>}
      <div className="divider" />
      {playing && !form && (
        <>
          <CommentPanel
            key={playing.id}
            code={code}
            token={token}
            recordingId={playing.id}
            comments={comments}
            current={current}
            onSeek={(seconds) => playerRef.current?.seek(seconds)}
            onChanged={() => reloadComments(playing.id)}
          />
          <div className="divider" />
        </>
      )}
      {form ? (
        <RecordingForm
          kind={form}
          code={code}
          songId={songId}
          token={token}
          onCancel={() => setForm(null)}
          onLoginRequired={() => goLogin(form)}
          onDone={async () => {
            setForm(null)
            await reload().catch((err) => setError(messageOf(err)))
          }}
        />
      ) : (
        <section className="field">
          <div className="section-head">
            합주 기록
            {selected && (
              <button type="button" className="text-button" disabled={opening} onClick={() => open('video')}>
                영상 링크 등록
              </button>
            )}
          </div>
          {song && !selected && <p className="sub">합주곡으로 확정된 곡에만 합주 기록을 올릴 수 있어요.</p>}
          {groups && groups.length === 0 && selected && <p className="sub">아직 올린 합주 기록이 없어요.</p>}
          {groups?.map((group) => (
            <div key={group.rehearsalDate} className="record-group">
              <h2 className="record-date">{dateLabel(group.rehearsalDate)}</h2>
              <ul className="song-list">
                {group.recordings.map((recording) => (
                  <RecordingRow
                    key={recording.id}
                    recording={recording}
                    playing={playing?.id === recording.id}
                    onPlay={() => play(recording)}
                    onDelete={() => remove(recording)}
                  />
                ))}
              </ul>
            </div>
          ))}
        </section>
      )}
      {selected && !form && (
        <div className="bottom-cta">
          <button type="button" className="primary" disabled={opening} onClick={() => open('audio')}>
            합주 녹음 올리기
          </button>
        </div>
      )}
    </main>
  )
}

function RecordingRow({
  recording,
  playing,
  onPlay,
  onDelete,
}: {
  recording: Recording
  playing: boolean
  onPlay: () => void
  onDelete: () => Promise<void>
}) {
  const [confirming, setConfirming] = useState(false)
  const [deleting, setDeleting] = useState(false)
  const [error, setError] = useState('')
  const meta = [recording.uploader ?? '탈퇴한 멤버', recording.place].filter(Boolean).join(' · ')

  async function confirmDelete() {
    setDeleting(true)
    setError('')
    try {
      await onDelete()
    } catch (err) {
      setError(messageOf(err))
      setDeleting(false)
    }
  }

  return (
    <li className="candidate">
      <div className="song-row">
        {recording.type === 'AUDIO' ? (
          <button type="button" className="record-play" aria-pressed={playing} onClick={onPlay}>
            {playing ? '재생 중' : '듣기'}
          </button>
        ) : (
          // FR-12: 영상은 링크만 저장한다. 원래 사이트에서 연다
          <a className="record-play" href={recording.videoUrl ?? undefined} target="_blank" rel="noopener noreferrer">
            영상 열기
          </a>
        )}
        <div className="song-text">
          <span className="song-title">{recordingLabel(recording)}</span>
          <span className="song-meta">{meta}</span>
        </div>
        {recording.deletable && !confirming && (
          <button type="button" className="text-button" onClick={() => setConfirming(true)}>
            삭제
          </button>
        )}
      </div>
      {confirming && (
        <div className="confirm-select">
          <p className="sub">
            {recording.type === 'AUDIO' ? '이 녹음을 지울까요? 파일도 함께 지워져요.' : '이 영상 링크를 지울까요?'}
          </p>
          <div className="actions">
            <button type="button" className="secondary" disabled={deleting} onClick={() => setConfirming(false)}>
              취소
            </button>
            <button type="button" className="secondary danger-text" disabled={deleting} onClick={confirmDelete}>
              삭제
            </button>
          </div>
        </div>
      )}
      {error && <p className="error">{error}</p>}
    </li>
  )
}

function RecordingForm({
  kind,
  code,
  songId,
  token,
  onCancel,
  onLoginRequired,
  onDone,
}: {
  kind: FormKind
  code: string
  songId: number
  token: () => string
  onCancel: () => void
  onLoginRequired: () => void
  onDone: () => void
}) {
  const [file, setFile] = useState<File | null>(null)
  const [url, setUrl] = useState('')
  const [rehearsalDate, setRehearsalDate] = useState(today)
  const [place, setPlace] = useState('')
  const [progress, setProgress] = useState<number | null>(null)
  const [error, setError] = useState('')
  const submitting = progress !== null

  function pick(picked: File | null) {
    setError('')
    setFile(null)
    if (!picked) return
    const extension = picked.name.split('.').pop()?.toLowerCase() ?? ''
    if (!RECORDING_EXTENSIONS.includes(extension)) return setError('m4a·mp3·aac 녹음 파일만 올릴 수 있어요')
    if (picked.size > MAX_RECORDING_BYTES) return setError('100MB 이하 파일만 올릴 수 있어요')
    setFile(picked)
  }

  const trimmedUrl = url.trim()
  const validUrl = /^https?:\/\/\S+$/.test(trimmedUrl)
  const ready = !!rehearsalDate && (kind === 'audio' ? !!file : validUrl)

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (!ready || submitting) return
    setError('')
    setProgress(0)
    try {
      if (kind === 'audio' && file) {
        await uploadRecording(code, token(), songId, { file, rehearsalDate, place: place.trim() }, setProgress)
      } else {
        await addVideoLink(code, token(), songId, { url: trimmedUrl, rehearsalDate, place: place.trim() })
      }
      onDone()
    } catch (err) {
      // 양식을 여는 사이 로그인 세션이 끝났으면 다시 로그인하게 보낸다
      if (err instanceof ApiError && err.status === 401) return onLoginRequired()
      setError(messageOf(err))
      setProgress(null)
    }
  }

  return (
    <form className="field record-form" onSubmit={submit}>
      <h2 className="record-date">{kind === 'audio' ? '합주 녹음 올리기' : '영상 링크 등록'}</h2>
      {kind === 'audio' ? (
        <label className="field">
          녹음 파일 (m4a·mp3·aac, 100MB 이하)
          <input
            type="file"
            accept=".m4a,.mp3,.aac,audio/mp4,audio/x-m4a,audio/mpeg,audio/aac"
            disabled={submitting}
            onChange={(e) => pick(e.target.files?.[0] ?? null)}
          />
        </label>
      ) : (
        <label className="field">
          영상 링크
          <input
            type="url"
            inputMode="url"
            value={url}
            disabled={submitting}
            onChange={(e) => setUrl(e.target.value)}
            placeholder="https://"
          />
        </label>
      )}
      <label className="field">
        합주 날짜
        <input
          type="date"
          required
          value={rehearsalDate}
          disabled={submitting}
          onChange={(e) => setRehearsalDate(e.target.value)}
        />
      </label>
      <label className="field">
        장소 (선택)
        <input
          value={place}
          maxLength={MAX_PLACE}
          disabled={submitting}
          onChange={(e) => setPlace(e.target.value)}
          placeholder="예: 학생회관 B101"
        />
      </label>
      {kind === 'audio' && progress !== null && (
        <div className="upload-progress">
          <progress value={progress} max={1} />
          <span>{Math.round(progress * 100)}%</span>
        </div>
      )}
      {error && <p className="error">{error}</p>}
      <div className="actions">
        <button type="button" className="secondary" disabled={submitting} onClick={onCancel}>
          취소
        </button>
        <button type="submit" className="primary form-submit" disabled={!ready || submitting}>
          {kind === 'audio' ? '올리기' : '등록'}
        </button>
      </div>
    </form>
  )
}
