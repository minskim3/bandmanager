// YouTube IFrame Player API (FR-7). 쓰는 부분만 타입을 적는다.
// https://developers.google.com/youtube/iframe_api_reference

export const PlayerState = { ENDED: 0, PLAYING: 1, PAUSED: 2 } as const

export type YtPlayer = {
  loadVideoById(videoId: string): void
  pauseVideo(): void
  destroy(): void
}

type YtPlayerOptions = {
  width: string
  height: string
  videoId: string
  playerVars: Record<string, string | number>
  events: {
    onStateChange?: (event: { data: number }) => void
    onError?: (event: { data: number }) => void
    onAutoplayBlocked?: () => void
  }
}

declare global {
  interface Window {
    YT?: { Player: new (element: HTMLElement, options: YtPlayerOptions) => YtPlayer }
    onYouTubeIframeAPIReady?: () => void
  }
}

let loading: Promise<NonNullable<Window['YT']>> | null = null

/** 스크립트는 처음 재생할 때 한 번만 불러온다. */
export function loadYoutubeApi(): Promise<NonNullable<Window['YT']>> {
  if (window.YT?.Player) return Promise.resolve(window.YT)
  loading ??= new Promise((resolve, reject) => {
    window.onYouTubeIframeAPIReady = () => resolve(window.YT!)
    const script = document.createElement('script')
    script.src = 'https://www.youtube.com/iframe_api'
    script.onerror = () => {
      loading = null
      reject(new Error('YouTube 플레이어를 불러오지 못했어요'))
    }
    document.head.append(script)
  })
  return loading
}
