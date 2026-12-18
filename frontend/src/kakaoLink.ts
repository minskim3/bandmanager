import { ApiError, linkAccount, loadToken, saveToken, type Member } from './api'

/**
 * FR-22: 카카오 로그인에서 돌아오면 지금 기기의 멤버와 계정을 연결한다.
 * 계정이 이 밴드의 다른 멤버와 이미 연결되어 있으면 서버가 준 그 멤버의 토큰으로 바꾼다 (FR-22.2).
 * 지금 멤버가 다른 계정과 연결되어 있으면 409 ApiError (FR-22.3).
 */
export async function linkKakaoAccount(code: string): Promise<Member> {
  const token = loadToken(code)
  if (!token) throw new ApiError(401, '먼저 밴드에 입장해 주세요')
  const linked = await linkAccount(code, token)
  if (linked.token) saveToken(code, linked.token)
  return { memberId: linked.memberId, nickname: linked.nickname }
}
