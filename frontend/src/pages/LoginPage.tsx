import { useNavigate, useSearchParams } from 'react-router'
import { kakaoLoginUrl } from '../api'
import TopBar from '../components/TopBar'

// 카카오 말풍선 심볼
function KakaoSymbol() {
  return (
    <svg width="18" height="18" viewBox="0 0 18 18" aria-hidden="true">
      <path
        fill="currentColor"
        d="M9 1.5C4.58 1.5 1 4.3 1 7.75c0 2.24 1.5 4.2 3.76 5.3l-.77 2.83c-.07.25.22.45.43.3l3.36-2.23c.4.04.8.07 1.22.07 4.42 0 8-2.8 8-6.27S13.42 1.5 9 1.5z"
      />
    </svg>
  )
}

// FR-20, FR-21: 합주 기록을 올리려 할 때나 밴드 홈 오른쪽 위 "로그인"을 눌렀을 때 오는 화면. 로그인 콜백이 실패해도 여기로 온다 (?error=1)
export default function LoginPage() {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  // 이 사이트 안의 경로만 받는다 (서버 safeReturnTo와 같은 기준)
  const requested = searchParams.get('returnTo') ?? ''
  const returnTo = requested.startsWith('/') && !requested.startsWith('//') && !requested.includes('\\') ? requested : '/'
  const failed = searchParams.get('error') === '1'

  return (
    <main className="page login-page">
      <TopBar title="로그인" onBack={() => navigate(returnTo, { replace: true })} />
      <section className="login-intro">
        <h2>
          카카오로 로그인하면
          <br />
          합주 기록을 올릴 수 있어요
        </h2>
        <p className="sub">누가 올렸는지 남기고, 내가 올린 기록만 지울 수 있게 하려는 거예요.</p>
      </section>
      <ul className="login-points">
        <li>둘러보기·투표·댓글은 로그인 없이 지금처럼 할 수 있어요</li>
        <li>받는 정보는 카카오 회원번호와 닉네임뿐이에요</li>
      </ul>
      <div className="bottom-cta">
        {failed && <p className="error login-error">로그인하지 못했어요. 다시 로그인해 주세요</p>}
        <button type="button" className="kakao-login" onClick={() => (location.href = kakaoLoginUrl(returnTo))}>
          <KakaoSymbol />
          카카오 로그인
        </button>
      </div>
    </main>
  )
}
