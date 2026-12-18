import { useEffect, useRef, useState } from 'react'
import type { Song } from '../api'
import { loadYoutubeApi, PlayerState, type YtPlayer } from '../youtubePlayer'

/**
 * 재생을 누를 때마다 새로 만들고, 부모가 key={id}로 플레이어를 새로 띄운다.
 * queue는 그 순간의 곡 순서이고, 재생하는 동안 바뀌지 않는다 (FR-7.4).
 */
export type PlaySession = { id: number; queue: Song[]; startIndex: number }

// FR-7: 곡 듣기. 이전/다음으로 넘기고, 곡이 끝나면 멈춘다. 플레이어는 숨기지 않고 화면에 보여준다 (FR-7.7, NFR-17)
export default function QueuePlayer({ session, onClose }: { session: PlaySession; onClose: () => void }) {
  const { queue, startIndex } = session
  const holder = useRef<HTMLDivElement>(null)
  const player = useRef<YtPlayer | null>(null)
  const [index, setIndex] = useState(startIndex)
  const [finished, setFinished] = useState(false)
  const [notice, setNotice] = useState('')
  // 플레이어 이벤트에서 지금 위치를 읽기 위해 상태와 함께 둔다
  const indexRef = useRef(startIndex)
  // 재생할 수 없는 곡은 움직이던 방향으로 건너뛴다. 이전 곡을 눌렀는데 다시 뒤로 가지 않게
  const directionRef = useRef<1 | -1>(1)

  function go(next: number) {
    // FR-7.5: 처음과 끝에서는 더 넘어가지 않는다
    if (next < 0 || next >= queue.length) return
    directionRef.current = next < indexRef.current ? -1 : 1
    indexRef.current = next
    setIndex(next)
    setFinished(false)
    player.current?.loadVideoById(queue[next].videoId)
  }
  // 플레이어 이벤트는 처음 만들 때 한 번 등록되므로, 최신 go를 ref로 넘긴다
  const goRef = useRef(go)
  useEffect(() => {
    goRef.current = go
  })

  useEffect(() => {
    let cancelled = false
    loadYoutubeApi()
      .then((YT) => {
        if (cancelled || !holder.current) return
        // YT.Player는 넘겨준 요소를 iframe으로 바꿔 끼운다. React가 관리하는 요소를 넘기지 않도록 따로 만든다
        const target = document.createElement('div')
        holder.current.append(target)
        player.current = new YT.Player(target, {
          width: '100%',
          height: '100%',
          // 플레이어를 불러오는 동안 이전/다음을 눌렀을 수 있으니, 처음 곡이 아니라 지금 위치의 곡으로 만든다
          videoId: queue[indexRef.current].videoId,
          playerVars: { autoplay: 1, playsinline: 1, rel: 0, origin: window.location.origin },
          events: {
            // FR-7.2: 곡이 끝나면 멈춘다. 다음 곡은 멤버가 넘긴다
            onStateChange: (event) => {
              if (event.data === PlayerState.ENDED) setFinished(true)
            },
            // FR-7.6: 삭제·비공개·퍼가기 금지 영상은 건너뛴다
            onError: () => {
              setNotice(`'${queue[indexRef.current].title}'은(는) 재생할 수 없어서 건너뛰었어요`)
              goRef.current(indexRef.current + directionRef.current)
            },
            // 휴대폰 브라우저는 영상을 바로 틀지 못하게 할 때가 있다. 그때는 영상 위의 재생 버튼을 누르면 된다
            onAutoplayBlocked: () => setNotice('영상 가운데의 재생 버튼을 눌러 들어 보세요'),
          },
        })
      })
      .catch((err: Error) => setNotice(err.message))

    // 화면을 떠나면 멈춘다. 백그라운드 재생을 하지 않는다 (FR-7.7, NFR-17)
    const pauseWhenHidden = () => {
      if (document.hidden) player.current?.pauseVideo()
    }
    document.addEventListener('visibilitychange', pauseWhenHidden)
    return () => {
      cancelled = true
      document.removeEventListener('visibilitychange', pauseWhenHidden)
      player.current?.destroy()
      player.current = null
    }
  }, [queue, startIndex])

  const song = queue[index]
  return (
    <section className="queue-player" aria-label="곡 듣기">
      <div className="player-frame" ref={holder} />
      <div className="player-info">
        <div className="song-text">
          <span className="song-title">{song.title}</span>
          <span className="song-meta">
            {song.artist} · {index + 1} / {queue.length}
          </span>
        </div>
        <button type="button" className="secondary" onClick={onClose}>
          닫기
        </button>
      </div>
      {finished && (
        <p className="sub">{index < queue.length - 1 ? '다 들었어요. 다음 곡을 눌러 이어 들어 보세요.' : '마지막 곡까지 들었어요.'}</p>
      )}
      {notice && <p className="sub">{notice}</p>}
      <div className="actions">
        <button type="button" className="secondary player-step" disabled={index === 0} onClick={() => go(index - 1)}>
          이전 곡
        </button>
        <button
          type="button"
          className="secondary player-step"
          disabled={index >= queue.length - 1}
          onClick={() => go(index + 1)}
        >
          다음 곡
        </button>
      </div>
    </section>
  )
}
