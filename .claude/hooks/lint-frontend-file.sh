#!/bin/bash
# PostToolUse(Edit|Write): 프론트엔드 ts/tsx 파일을 고치면 그 파일만 oxlint로 검사한다.
# 문제가 있으면 exit 2로 결과를 Claude에게 돌려준다 (편집 자체는 이미 끝난 상태).

f=$(jq -r '.tool_input.file_path // .tool_response.filePath // empty')
[[ "$f" =~ /frontend/src/.*\.(ts|tsx)$ ]] || exit 0
[ -f "$f" ] || exit 0

root="${CLAUDE_PROJECT_DIR:-$(git -C "$(dirname "$f")" rev-parse --show-toplevel 2>/dev/null)}"
cd "$root/frontend" 2>/dev/null || exit 0
[ -x node_modules/.bin/oxlint ] || exit 0

out=$(node_modules/.bin/oxlint --deny-warnings "$f" 2>&1) && exit 0
echo "oxlint: $f" >&2
echo "$out" | tail -30 >&2
exit 2
