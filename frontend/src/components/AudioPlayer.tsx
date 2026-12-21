import { Pause, Play, RotateCcw, RotateCw } from 'lucide-react'
import { useEffect, useImperativeHandle, useRef, useState, type Ref } from 'react'
import { clock } from '../clock'

const SKIP_SECONDS = 5

export type AudioPlayerHandle = { seek: (seconds: number) => void }

// FR-15: 재생/일시정지, 5초 앞뒤 이동, 재생 바로 위치 이동. 녹음이 바뀌면 key로 새로 만든다
// FR-18: markers(댓글의 재생 위치)를 재생 바 위에 점으로 찍는다
export default function AudioPlayer({
  ref,
  url,
  label,
  markers,
  onTimeChange,
  onClose,
}: {
  ref?: Ref<AudioPlayerHandle>
  url: string
  label: string
  markers: number[]
  onTimeChange: (seconds: number) => void
  onClose: () => void
}) {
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
    // 길이를 받기 전이면(댓글을 먼저 누른 경우) 끝은 브라우저에 맡긴다
    const end = duration || audio.duration
    audio.currentTime = Number.isFinite(end) && end > 0 ? Math.min(Math.max(0, seconds), end) : Math.max(0, seconds)
    setCurrent(audio.currentTime)
    onTimeChange(audio.currentTime)
  }

  useImperativeHandle(ref, () => ({ seek }))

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
        onTimeUpdate={(e) => {
          setCurrent(e.currentTarget.currentTime)
          onTimeChange(e.currentTarget.currentTime)
        }}
        onLoadedMetadata={(e) => setDuration(e.currentTarget.duration)}
      />
      <div className="audio-head">
        <span className="song-title">{label}</span>
        <button type="button" className="text-button" onClick={onClose}>
          닫기
        </button>
      </div>
      <div className="audio-track">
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
        {duration > 0 && (
          <div className="audio-markers" aria-hidden="true">
            {markers
              .filter((seconds) => seconds <= duration)
              .map((seconds, index) => (
                <span key={index} className="audio-marker" style={{ left: `${(seconds / duration) * 100}%` }} />
              ))}
          </div>
        )}
      </div>
      <div className="audio-time">
        <span>{clock(current)}</span>
        <span>{clock(duration)}</span>
      </div>
      <div className="audio-controls">
        <button type="button" className="audio-skip" aria-label="5초 뒤로" onClick={() => seek(current - SKIP_SECONDS)}>
          <RotateCcw size={32} strokeWidth={1.75} aria-hidden="true" />
          <span className="audio-skip-label" aria-hidden="true">5</span>
        </button>
        <button type="button" className="audio-toggle" aria-label={playing ? '일시정지' : '재생'} onClick={toggle}>
          {playing ? (
            <Pause size={24} fill="currentColor" aria-hidden="true" />
          ) : (
            <Play size={24} fill="currentColor" aria-hidden="true" />
          )}
        </button>
        <button type="button" className="audio-skip" aria-label="5초 앞으로" onClick={() => seek(current + SKIP_SECONDS)}>
          <RotateCw size={32} strokeWidth={1.75} aria-hidden="true" />
          <span className="audio-skip-label" aria-hidden="true">5</span>
        </button>
      </div>
    </section>
  )
}
