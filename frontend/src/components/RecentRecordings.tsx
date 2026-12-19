import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { getRecentRecordings, loadToken, type RecentRecording } from '../api'
import { clock } from '../clock'
import { PLAY_PARAM } from '../pages/SongPage'

const shortDate = (isoDate: string) => {
  const [, m, d] = isoDate.split('-').map(Number)
  return `${m}월 ${d}일`
}

// FR-14: 밴드 홈의 최근 녹음 4개와 마지막 댓글. 누르면 그 곡의 합주 기록에서 바로 재생한다
export default function RecentRecordings({ code }: { code: string }) {
  const [recent, setRecent] = useState<RecentRecording[]>([])

  useEffect(() => {
    let cancelled = false
    // 못 받아도 홈은 그대로 쓸 수 있게, 실패하면 이 영역만 숨긴다
    getRecentRecordings(code, loadToken(code) ?? '')
      .then((list) => !cancelled && setRecent(list))
      .catch(() => {})
    return () => {
      cancelled = true
    }
  }, [code])

  if (recent.length === 0) return null
  return (
    <>
      <div className="divider" />
      <section className="field">
        최근 녹음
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
      </section>
    </>
  )
}
