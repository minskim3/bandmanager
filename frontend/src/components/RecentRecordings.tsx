import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { getRecentRecordings, loadToken, type RecentRecording } from '../api'
import { clock } from '../clock'
import { PLAY_PARAM } from '../pages/SongPage'

const shortDate = (isoDate: string) => {
  const [, m, d] = isoDate.split('-').map(Number)
  return `${m}월 ${d}일`
}

// FR-14: 밴드 홈 '녹음' 탭의 최근 녹음 4개와 마지막 댓글. 누르면 그 곡의 합주 기록에서 바로 재생한다
export default function RecentRecordings({ code }: { code: string }) {
  const [recent, setRecent] = useState<RecentRecording[] | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    let cancelled = false
    getRecentRecordings(code, loadToken(code) ?? '')
      .then((list) => !cancelled && setRecent(list))
      .catch((err) => !cancelled && setError(err instanceof Error ? err.message : '잠시 후 다시 시도해 주세요'))
    return () => {
      cancelled = true
    }
  }, [code])

  if (error) return <p className="error">{error}</p>
  if (!recent) return null
  if (recent.length === 0) return <p className="sub">아직 올린 녹음이 없어요. 합주곡의 합주 기록에서 올릴 수 있어요.</p>
  return (
    <ul className="recent-list">
      {recent.map((recording) => (
        <li key={recording.id}>
          <Link className="recent-item" to={`/b/${code}/songs/${recording.songId}?${PLAY_PARAM}=${recording.id}`}>
            <span className="song-title">{recording.songTitle}</span>
            <span className="song-meta">
              {[shortDate(recording.rehearsalDate), recording.uploader ?? '탈퇴한 멤버'].join(' · ')}
            </span>
            {recording.lastComment && (
              <span className="recent-comment">
                <span className="comment-time">{clock(recording.lastComment.seconds)}</span>
                <span className="comment-text">
                  <span className="comment-author">{recording.lastComment.nickname}</span>
                  {recording.lastComment.content}
                </span>
              </span>
            )}
          </Link>
        </li>
      ))}
    </ul>
  )
}
