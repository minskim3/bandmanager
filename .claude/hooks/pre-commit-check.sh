#!/bin/bash
# PreToolUse(Bash): 모든 Bash 호출에서 실행되고, `git commit`이 들어 있을 때만(`git add … && git commit` 포함) 프론트엔드가 바뀌었으면 린트를 돌린다.
# 테스트·빌드는 Stop 훅(stop-check.sh)이 턴 끝에 돌린다.
# 실패하면 exit 2로 커밋을 막고, 출력 끝부분을 Claude에게 돌려준다.

input=$(cat)
cmd=$(jq -r '.tool_input.command // empty' <<<"$input")
[[ "$cmd" =~ (^|[^[:alnum:]_-])git[[:space:]]+commit([[:space:]]|$) ]] || exit 0

root="${CLAUDE_PROJECT_DIR:-$(git rev-parse --show-toplevel 2>/dev/null)}"
cd "$root" || exit 0

# `git add ... && git commit`처럼 아직 스테이징 전일 수 있으므로 워킹트리 변경까지 본다.
changed=$( { git diff --cached --name-only; git diff --name-only; git ls-files --others --exclude-standard; } | sort -u)

if grep -q '^frontend/' <<<"$changed"; then
  out=$(cd frontend && npm run lint --silent 2>&1) || {
    echo "커밋 전 검사 실패: frontend npm run lint" >&2
    echo "$out" | tail -40 >&2
    echo "원인을 고친 뒤 다시 커밋하세요. 훅을 우회하지 마세요." >&2
    exit 2
  }
fi

exit 0
