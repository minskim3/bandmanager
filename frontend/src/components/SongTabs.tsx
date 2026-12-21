import { useEffect, useState } from 'react'
import { Heart } from 'lucide-react'
import { Link } from 'react-router'
import { getSongs, loadToken, selectSong, voteSong, type Song, type SongStatus } from '../api'
import QueuePlayer, { type PlaySession } from './QueuePlayer'
import RecentRecordings from './RecentRecordings'
import Thumbnail from './Thumbnail'

const messageOf = (err: unknown) => (err instanceof Error ? err.message : '잠시 후 다시 시도해 주세요')

// FR-10, 14: 합주곡 / 후보곡 / 최근 녹음 탭. 썸네일·영상 제목은 YouTube에서 받아온 그대로 보여준다 (NFR-17)
export default function SongTabs({ code }: { code: string }) {
  const token = loadToken(code) ?? ''
  const [songs, setSongs] = useState<Song[] | null>(null)
  const [tab, setTab] = useState<SongStatus | 'RECORDINGS'>('CANDIDATE')
  const [error, setError] = useState('')
  // 투표 요청이 끝나기 전에 다시 누르면 PUT·DELETE 순서가 꼬일 수 있어서, 그 곡의 버튼을 잠시 막는다
  const [voting, setVoting] = useState<ReadonlySet<number>>(new Set())
  const [playing, setPlaying] = useState<PlaySession | null>(null)

  useEffect(() => {
    let cancelled = false
    getSongs(code, token)
      .then((result) => {
        if (cancelled) return
        setSongs(result)
        // 확정한 곡이 있으면 합주곡부터 보여준다
        if (result.some((song) => song.status === 'SELECTED')) setTab('SELECTED')
      })
      .catch((err) => {
        if (!cancelled) setError(messageOf(err))
      })
    return () => {
      cancelled = true
    }
  }, [code, token])

  const update = (songId: number, change: Partial<Song>) =>
    setSongs((current) => current && current.map((song) => (song.id === songId ? { ...song, ...change } : song)))

  // FR-8: 누르자마자 바꾸고, 실패하면 되돌린다. 순서는 바로 바꾸지 않는다 (줄이 움직이지 않게)
  async function toggleVote(song: Song) {
    if (voting.has(song.id)) return
    const vote = !song.myVote
    setError('')
    setVoting((ids) => new Set(ids).add(song.id))
    update(song.id, { myVote: vote, voteCount: song.voteCount + (vote ? 1 : -1) })
    try {
      await voteSong(code, token, song.id, vote)
    } catch (err) {
      update(song.id, { myVote: song.myVote, voteCount: song.voteCount })
      setError(messageOf(err))
    } finally {
      setVoting((ids) => {
        const next = new Set(ids)
        next.delete(song.id)
        return next
      })
    }
  }

  // FR-9
  async function select(song: Song) {
    setError('')
    try {
      await selectSong(code, token, song.id)
      update(song.id, { status: 'SELECTED' })
    } catch (err) {
      setError(messageOf(err))
    }
  }

  const selected = songs?.filter((song) => song.status === 'SELECTED') ?? []
  const candidates = songs?.filter((song) => song.status === 'CANDIDATE') ?? []
  const shown = tab === 'SELECTED' ? selected : candidates

  // FR-7.1, 7.4: 지금 보이는 탭의 순서를 그대로 재생 목록으로 고정한다
  const play = (index: number) => setPlaying((current) => ({ id: (current?.id ?? 0) + 1, queue: shown, startIndex: index }))

  return (
    <section className="field">
      {playing && <QueuePlayer key={playing.id} session={playing} onClose={() => setPlaying(null)} />}
      <div className="tabs" role="tablist">
        <button type="button" role="tab" className="tab" aria-selected={tab === 'SELECTED'} onClick={() => setTab('SELECTED')}>
          합주곡 {songs && selected.length}
        </button>
        <button type="button" role="tab" className="tab" aria-selected={tab === 'CANDIDATE'} onClick={() => setTab('CANDIDATE')}>
          후보곡 {songs && candidates.length}
        </button>
        <button type="button" role="tab" className="tab" aria-selected={tab === 'RECORDINGS'} onClick={() => setTab('RECORDINGS')}>
          녹음
        </button>
      </div>
      {tab === 'RECORDINGS' && <RecentRecordings code={code} />}
      {error && <p className="error">{error}</p>}
      {tab !== 'RECORDINGS' && songs && shown.length === 0 && (
        <p className="sub">
          {tab === 'SELECTED'
            ? '아직 확정한 합주곡이 없어요. 후보곡 탭에서 투표하고 확정해 보세요.'
            : '아직 후보곡이 없어요. 같이 해 보고 싶은 곡을 추가해 보세요.'}
        </p>
      )}
      {tab !== 'RECORDINGS' && shown.length > 0 && (
        <>
          <span className="source-label">영상 정보 제공: YouTube</span>
          <ul className="song-list">
            {shown.map((song, index) =>
              tab === 'CANDIDATE' ? (
                <CandidateRow
                  key={song.id}
                  song={song}
                  voting={voting.has(song.id)}
                  onPlay={() => play(index)}
                  onVote={() => toggleVote(song)}
                  onSelect={() => select(song)}
                />
              ) : (
                <li key={song.id} className="song-row">
                  <SongInfo song={song} onPlay={() => play(index)} />
                  {/* FR-13: 합주곡마다 합주 기록 */}
                  <Link className="record-link" to={`/b/${code}/songs/${song.id}`}>
                    합주 기록
                  </Link>
                </li>
              ),
            )}
          </ul>
        </>
      )}
    </section>
  )
}

function SongInfo({ song, onPlay }: { song: Song; onPlay: () => void }) {
  return (
    <>
      <button type="button" className="play-thumb" aria-label={`${song.title} 듣기`} onClick={onPlay}>
        <Thumbnail url={song.thumbnailUrl} />
      </button>
      <div className="song-text">
        <span className="song-title">{song.title}</span>
        <span className="song-meta">{song.artist}</span>
        {song.videoTitle && <span className="song-meta">{song.videoTitle}</span>}
      </div>
    </>
  )
}

function CandidateRow({
  song,
  voting,
  onPlay,
  onVote,
  onSelect,
}: {
  song: Song
  voting: boolean
  onPlay: () => void
  onVote: () => void
  onSelect: () => Promise<void>
}) {
  // 확정은 되돌릴 수 없어서 한 번 더 묻는다
  const [confirming, setConfirming] = useState(false)
  const [busy, setBusy] = useState(false)

  async function confirm() {
    setBusy(true)
    await onSelect()
    setBusy(false)
    setConfirming(false)
  }

  return (
    <li className="candidate">
      <div className="song-row">
        <SongInfo song={song} onPlay={onPlay} />
        <button
          type="button"
          className="vote"
          aria-pressed={song.myVote}
          disabled={voting}
          aria-label={`${song.title} 투표${song.myVote ? ' 취소' : ''}, 지금 ${song.voteCount}표`}
          onClick={onVote}
        >
          <Heart size={18} strokeWidth={2.2} fill={song.myVote ? 'currentColor' : 'none'} aria-hidden="true" />
          {song.voteCount}
        </button>
      </div>
      {confirming ? (
        <div className="confirm-select">
          <span className="sub">합주곡으로 확정할까요? 되돌릴 수 없어요.</span>
          <div className="actions">
            <button type="button" className="secondary" disabled={busy} onClick={() => setConfirming(false)}>
              취소
            </button>
            <button type="button" className="secondary" disabled={busy} onClick={confirm}>
              확정
            </button>
          </div>
        </div>
      ) : (
        <button type="button" className="text-button" onClick={() => setConfirming(true)}>
          합주곡으로 확정
        </button>
      )}
    </li>
  )
}
