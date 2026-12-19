import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import { getAuthMe, KAKAO_LOGIN_FLAG, logout, withdraw, type Account, type Member } from '../api'
import { linkKakaoAccount } from '../kakaoLink'

const errorMessage = (err: unknown) => (err instanceof Error ? err.message : '잠시 후 다시 시도해 주세요')

// FR-22, FR-23: 카카오로 로그인한 경우에만 보인다. 로그인 버튼은 밴드 홈 오른쪽 위에 있다 (FR-21)
export default function AccountSection({
  code,
  onMemberChange,
  onLoggedInChange,
}: {
  code: string
  onMemberChange: (me: Member) => void
  onLoggedInChange: (loggedIn: boolean) => void
}) {
  const [searchParams, setSearchParams] = useSearchParams()
  const [account, setAccount] = useState<Account | null>(null)
  const [error, setError] = useState('')
  const [confirming, setConfirming] = useState(false)
  const [busy, setBusy] = useState(false)
  const returnedFromLogin = searchParams.get(KAKAO_LOGIN_FLAG) === '1'

  useEffect(() => {
    let cancelled = false
    if (returnedFromLogin) {
      // 새로고침해도 다시 연결하지 않도록 표시를 지운다
      setSearchParams(
        (params) => {
          params.delete(KAKAO_LOGIN_FLAG)
          return params
        },
        { replace: true },
      )
    }
    async function load() {
      try {
        // 로그인 여부를 확인하지 못했으면 다시 로그인할 수 있게 로그인 버튼을 보여준다
        const me = await getAuthMe().catch((err) => {
          if (!cancelled) onLoggedInChange(false)
          throw err
        })
        if (cancelled) return
        setAccount(me)
        onLoggedInChange(me !== null)
        if (me && returnedFromLogin) {
          const member = await linkKakaoAccount(code)
          if (!cancelled) onMemberChange(member)
        }
      } catch (err) {
        if (!cancelled) setError(errorMessage(err))
      }
    }
    load()
    return () => {
      cancelled = true
    }
    // 들어올 때 한 번만 확인한다
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [code])

  async function run(action: () => Promise<void>) {
    setBusy(true)
    setError('')
    try {
      await action()
      setAccount(null)
      onLoggedInChange(false)
      setConfirming(false)
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  if (!account && !error) return null
  return (
    <>
      <div className="divider" />
      <section className="field">
        계정
        {/* 로그인은 밴드와 상관없이 하나라서, 이 밴드의 멤버와 연결됐는지는 보여주지 않는다 (FR-22.4) */}
        {account && <p className="account-name">카카오 로그인됨 ({account.nickname ?? '닉네임 없음'})</p>}
        {error && <p className="error">{error}</p>}
        {account && !confirming && (
          <div className="actions">
            <button type="button" className="secondary" disabled={busy} onClick={() => run(logout)}>
              로그아웃
            </button>
            <button type="button" className="secondary" disabled={busy} onClick={() => setConfirming(true)}>
              탈퇴
            </button>
          </div>
        )}
        {account && confirming && (
          <div className="field">
            <p className="sub">
              탈퇴하면 카카오 연결을 끊고 계정 정보를 지워요. 이 밴드의 닉네임과 투표·댓글은 그대로 남아요.
            </p>
            <div className="actions">
              <button type="button" className="secondary" disabled={busy} onClick={() => setConfirming(false)}>
                취소
              </button>
              <button type="button" className="secondary danger-text" disabled={busy} onClick={() => run(withdraw)}>
                탈퇴하기
              </button>
            </div>
          </div>
        )}
      </section>
    </>
  )
}
