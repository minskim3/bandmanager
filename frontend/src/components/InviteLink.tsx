import { useState } from 'react'
import { inviteUrl } from '../api'

// FR-2: 초대 링크 복사
export default function InviteLink({ code }: { code: string }) {
  const [copied, setCopied] = useState(false)
  const url = inviteUrl(code)

  async function copy() {
    await navigator.clipboard.writeText(url)
    setCopied(true)
    setTimeout(() => setCopied(false), 2000)
  }

  return (
    <div className="invite">
      <span className="invite-url">{url}</span>
      <button type="button" className="secondary" onClick={copy}>
        {copied ? '복사했어요' : '링크 복사'}
      </button>
    </div>
  )
}
