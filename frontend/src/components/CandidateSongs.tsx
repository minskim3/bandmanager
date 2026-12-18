import { useEffect, useState } from 'react'
import { getSongs, loadToken, type Song } from '../api'
import Thumbnail from './Thumbnail'

// FR-5: 밴드 홈의 후보곡 목록. 썸네일·영상 제목은 YouTube에서 받아온 그대로 보여준다 (NFR-17)
export default function CandidateSongs({ code }: { code: string }) {
  const [songs, setSongs] = useState<Song[] | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    let cancelled = false
    getSongs(code, loadToken(code) ?? '', 'CANDIDATE')
      .then((result) => {
        if (!cancelled) setSongs(result)
      })
      .catch((err) => {
        if (!cancelled) setError(err instanceof Error ? err.message : '잠시 후 다시 시도해 주세요')
      })
    return () => {
      cancelled = true
    }
  }, [code])

  return (
    <section className="field">
      <div className="section-head">
        후보곡
        {songs && songs.length > 0 && <span className="source-label">영상 정보 제공: YouTube</span>}
      </div>
      {error && <p className="error">{error}</p>}
      {songs && songs.length === 0 && <p className="sub">아직 후보곡이 없어요. 같이 해 보고 싶은 곡을 추가해 보세요.</p>}
      {songs && songs.length > 0 && (
        <ul className="song-list">
          {songs.map((song) => (
            <li key={song.id} className="song-row">
              <Thumbnail url={song.thumbnailUrl} />
              <div className="song-text">
                <span className="song-title">{song.title}</span>
                <span className="song-meta">{song.artist}</span>
                {song.videoTitle && <span className="song-meta">{song.videoTitle}</span>}
              </div>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
