// 모바일 브라우저는 키보드가 올라와도 레이아웃 높이를 줄이지 않고 화면 아래를 덮는다.
// 보이는 영역(visualViewport)과 레이아웃 높이의 차이를 --keyboard-inset으로 넘겨
// 아래 고정 버튼(.bottom-cta)이 키보드 위에 오게 한다.
export function trackKeyboardInset() {
  const viewport = window.visualViewport
  if (!viewport) return

  const update = () => {
    const inset = Math.max(0, window.innerHeight - viewport.height - viewport.offsetTop)
    document.documentElement.style.setProperty('--keyboard-inset', `${Math.round(inset)}px`)
  }
  viewport.addEventListener('resize', update)
  viewport.addEventListener('scroll', update)
  update()
}
