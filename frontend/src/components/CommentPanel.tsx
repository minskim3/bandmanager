import { useState, type FormEvent } from 'react'
import { deleteComment, MAX_COMMENT, writeComment, type Comment } from '../api'
import { clock } from '../clock'

const messageOf = (err: unknown) => (err instanceof Error ? err.message : '잠시 후 다시 시도해 주세요')

// FR-17~19: 듣고 있는 녹음의 댓글. 로그인 없이 멤버 토큰으로 쓴다 (FR-21)
export default function CommentPanel({
  code,
  token,
  recordingId,
  comments,
  current,
  onSeek,
  onChanged,
}: {
  code: string
  token: () => string
  recordingId: number
  comments: Comment[]
  current: number
  onSeek: (seconds: number) => void
  onChanged: () => Promise<void>
}) {
  const [content, setContent] = useState('')
  // FR-17: 쓰기 시작한 순간의 위치에 단다. 쓰는 동안 재생이 흘러가도 위치가 바뀌지 않게
  const [pinned, setPinned] = useState<number | null>(null)
  const [sending, setSending] = useState(false)
  const [error, setError] = useState('')
  const seconds = pinned ?? Math.floor(current)
  const trimmed = content.trim()

  function edit(value: string) {
    setContent(value)
    if (!value) setPinned(null)
    else if (pinned === null) setPinned(Math.floor(current))
  }

  async function submit(e: FormEvent) {
    e.preventDefault()
    setSending(true)
    setError('')
    try {
      await writeComment(code, token(), recordingId, trimmed, seconds)
      setContent('')
      setPinned(null)
      await onChanged()
    } catch (err) {
      setError(messageOf(err))
    } finally {
      setSending(false)
    }
  }

  async function remove(comment: Comment) {
    setError('')
    try {
      await deleteComment(code, token(), comment.id)
      await onChanged()
    } catch (err) {
      setError(messageOf(err))
    }
  }

  return (
    <section className="field comments" aria-label="댓글">
      댓글 {comments.length}
      <form className="comment-form" onSubmit={submit}>
        <span className="comment-time">{clock(seconds)}</span>
        <input
          value={content}
          onChange={(e) => edit(e.target.value)}
          maxLength={MAX_COMMENT}
          placeholder="이 위치에 댓글 남기기"
          aria-label={`${clock(seconds)}에 댓글`}
        />
        <button type="submit" className="text-button" disabled={!trimmed || sending}>
          등록
        </button>
      </form>
      {error && <p className="error">{error}</p>}
      {comments.length === 0 && <p className="sub">듣다가 고칠 곳이나 좋은 곳을 남겨 보세요.</p>}
      <ul className="comment-list">
        {comments.map((comment) => (
          <li key={comment.id} className="comment">
            {/* FR-18: 누르면 그 위치로 이동 */}
            <button type="button" className="comment-body" onClick={() => onSeek(comment.seconds)}>
              <span className="comment-time">{clock(comment.seconds)}</span>
              <span className="comment-text">
                <span className="comment-author">{comment.nickname}</span>
                {comment.content}
              </span>
            </button>
            {comment.mine && (
              <button type="button" className="text-button" onClick={() => remove(comment)}>
                삭제
              </button>
            )}
          </li>
        ))}
      </ul>
    </section>
  )
}
