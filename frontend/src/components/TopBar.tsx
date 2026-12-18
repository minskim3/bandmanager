// 하위 화면 맨 위: 뒤로가기와 화면 제목. 뒤로가기 터치 영역은 44px (NFR-14)
export default function TopBar({ title, onBack }: { title: string; onBack: () => void }) {
  return (
    <header className="top-bar">
      <button type="button" className="back-button" aria-label="뒤로" onClick={onBack}>
        <svg width="24" height="24" viewBox="0 0 24 24" aria-hidden="true">
          <path d="M15 5l-7 7 7 7" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />
        </svg>
      </button>
      <h1>{title}</h1>
    </header>
  )
}
