#!/bin/bash
# Stop: Claude가 턴을 끝내기 전에 바뀐 쪽(backend/frontend)의 테스트·빌드를 돌린다.
# 실패하면 exit 2로 종료를 막고, 출력 끝부분을 Claude에게 돌려준다.
# 이미 한 번 막혀서 이어 가는 중(stop_hook_active)이면 무한 반복을 피하려고 통과시킨다.

input=$(cat)
[ "$(jq -r '.stop_hook_active // false' <<<"$input")" = "true" ] && exit 0

root="${CLAUDE_PROJECT_DIR:-$(git rev-parse --show-toplevel 2>/dev/null)}"
cd "$root" || exit 0

changed=$( { git diff HEAD --name-only; git ls-files --others --exclude-standard; } 2>/dev/null | sort -u)
grep -qE '^(backend|frontend)/' <<<"$changed" || exit 0

# 마지막으로 통과한 뒤 코드가 그대로면 다시 돌리지 않는다.
stamp="$(git rev-parse --git-dir)/claude-stop-check"
untracked=$(git ls-files --others --exclude-standard -- backend frontend)
hash=$( { git diff HEAD -- backend frontend; [ -n "$untracked" ] && xargs cat <<<"$untracked"; } 2>/dev/null | git hash-object --stdin)
[ -f "$stamp" ] && [ "$(cat "$stamp")" = "$hash" ] && exit 0

fail() {
  echo "턴 종료 전 검사 실패: $1" >&2
  echo "$2" | tail -40 >&2
  echo "원인을 고치거나, 고칠 수 없으면 사용자에게 실패 내용을 알리세요." >&2
  exit 2
}

if grep -q '^backend/' <<<"$changed"; then
  docker info >/dev/null 2>&1 || fail "Docker가 꺼져 있어 백엔드 테스트(Testcontainers)를 돌릴 수 없습니다. Docker를 켜 달라고 사용자에게 요청하세요." ""
  out=$(cd backend && ./gradlew test --console=plain -q 2>&1) || fail "backend ./gradlew test" "$out"
fi

if grep -q '^frontend/' <<<"$changed"; then
  out=$(cd frontend && npm run build --silent 2>&1) || fail "frontend npm run build (tsc)" "$out"
fi

echo "$hash" >"$stamp"
exit 0
