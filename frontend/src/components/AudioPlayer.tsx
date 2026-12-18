import { useEffect, useRef, useState } from 'react'

const SKIP_SECONDS = 5

const clock = (seconds: number) => {
  const s = Math.max(0, Math.floor(seconds))
  return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`
}

// FR-15: 재생/일시정지, 5초 앞뒤 이동, 재생 바로 위치 이동. 녹음이 바뀌면 key로 새로 만든다
export default function AudioPlayer({ url, label, onClose }: { url: string; label: string; onClose: () => void }) {
  const audioRef = useRef<HTMLAudioElement>(null)
  const [playing, setPlaying] = useState(false)
  const [current, setCurrent] = useState(0)
  const [duration, setDuration] = useState(0)

  useEffect(() => {
    // 브라우저가 막으면 멈춘 채로 두고, 재생 버튼을 누르면 된다
    audioRef.current?.play().catch(() => {})
  }, [])

  function seek(seconds: number) {
    const audio = audioRef.current
    if (!audio) return
    audio.currentTime = Math.min(Math.max(0, seconds), duration || audio.duration || 0)
    setCurrent(audio.currentTime)
  }

  function toggle() {
    const audio = audioRef.current
    if (!audio) return
    if (audio.paused) audio.play().catch(() => {})
    else audio.pause()
  }

  return (
    <section className="audio-player" aria-label="녹음 재생">
      <audio
        ref={audioRef}
        src={url}
        preload="metadata"
        onPlay={() => setPlaying(true)}
        onPause={() => setPlaying(false)}
        onTimeUpdate={(e) => setCurrent(e.currentTarget.currentTime)}
        onLoadedMetadata={(e) => setDuration(e.currentTarget.duration)}
      />
      <div className="audio-head">
        <span className="song-title">{label}</span>
        <button type="button" className="text-button" onClick={onClose}>
          닫기
        </button>
      </div>
      <input
        type="range"
        className="audio-seek"
        aria-label="재생 위치"
        min={0}
        max={duration || 0}
        step={1}
        value={Math.min(current, duration || 0)}
        onChange={(e) => seek(Number(e.target.value))}
      />
      <div className="audio-time">
        <span>{clock(current)}</span>
        <span>{clock(duration)}</span>
      </div>
      <div className="audio-controls">
        <button type="button" className="secondary" onClick={() => seek(current - SKIP_SECONDS)}>
          5초 뒤로
        </button>
        <button type="button" className="secondary audio-toggle" onClick={toggle}>
          {playing ? '일시정지' : '재생'}
        </button>
        <button type="button" className="secondary" onClick={() => seek(current + SKIP_SECONDS)}>
          5초 앞으로
        </button>
      </div>
    </section>
  )
}
