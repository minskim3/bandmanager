import { useState } from 'react'
import { inviteUrl } from '../api'

// FR-2: 초대 링크 복사
export default function InviteLink({ code }: { code: string }) {
  const [status, setStatus] = useState<'idle' | 'copied' | 'failed'>('idle')
  const url = inviteUrl(code)

  async function copy() {
    try {
      // HTTPS나 localhost가 아니면 navigator.clipboard가 없다 (예: 휴대폰에서 http://192.168.x.x)
      await navigator.clipboard.writeText(url)
      setStatus('copied')
      setTimeout(() => setStatus('idle'), 2000)
    } catch {
      setStatus('failed')
    }
  }

  return (
    <div className="field">
      <div className="invite">
        <span className="invite-url">{url}</span>
        <button type="button" className="secondary" onClick={copy}>
          {status === 'copied' ? '복사했어요' : '링크 복사'}
        </button>
      </div>
      {status === 'failed' && (
        <p className="sub">
          복사하지 못했어요. 아래 링크를 길게 눌러 복사해 주세요.
          <br />
          <span className="invite-url-full">{url}</span>
        </p>
      )}
    </div>
  )
}
