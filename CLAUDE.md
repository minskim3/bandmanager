# bandmanager

대학 밴드 동아리용 **밴드 합주 도우미**. 곡 선정(유튜브 검색 + 듣기 + 투표)과 합주 녹음 아카이브(타임스탬프 댓글)를 한곳에서 한다. "녹음 서비스"가 아니다. 녹음은 기능 중 하나다.

## 먼저 읽을 문서

- `docs/requirements.md`: 기능(FR-n)·비기능(NFR-n) 요구사항. **범위 판단의 기준**이다. 여기 없는 기능은 만들지 않고, "MVP 제외" 목록은 건드리지 않는다.
- `docs/design.md`: 도메인 모델, API, 업로드 흐름, 개발 순서. requirements.md와 어긋나면 requirements.md가 우선이고, 어긋난 점을 사용자에게 알린다.
- 커밋 메시지나 PR에 관련 요구사항 ID(FR-11 등)를 적는다.
- 새 FR이나 예외 상황이 많은 FR의 완료 기준은 EARS 형식으로 쓴다 (requirements.md 머리말 참고).

## 구조와 명령어

| 위치 | 스택 | 명령 |
|---|---|---|
| `backend/` | Spring Boot 4.2, Java 21, JPA, PostgreSQL 17 | `./gradlew test`, `./gradlew bootRun` (:8080) |
| `frontend/` | React 19, TypeScript, Vite, oxlint | `npm run lint`, `npm run build`(tsc 포함), `npm run dev` (:5180, `/api` → 8080 프록시) |
| 루트 | docker compose | `docker compose up -d` (로컬 PostgreSQL) |

- 백엔드 테스트는 Testcontainers(postgres:17)를 쓴다. **Docker가 켜져 있어야** 한다.
- 명령은 각 디렉터리 안에서 실행한다 (`cd backend && ./gradlew test`).

## 지켜야 할 결정 (다시 논의하지 않는다)

- **인증:** 초대 링크 + 닉네임 + 기기 멤버 토큰으로 둘러보기·투표·댓글. **카카오 로그인은 합주 기록 업로드·삭제에만** 요구한다 (FR-20~23).
- **곡 추가:** YouTube Data API `search.list`로 검색해서 추가한다. 서비스 전체 하루 100회 한도라서 검색 버튼을 눌렀을 때만 호출하고, API 키는 서버에만 둔다 (FR-5). 재생은 IFrame Player API.
- **업로드:** multipart → 서버 검증 → S3로 스트리밍. 업로드용 presigned URL 아님. m4a/mp3/aac만, 100MB 이하, ffmpeg 변환 없음.
- **저장소:** AWS S3 비공개 버킷(서울), 재생은 짧은 서명(presigned) URL. 녹음 버킷과 백업 버킷은 나눈다. 재생 트래픽이 매달 100GB를 넘으면 CloudFront를 붙이는데, 그때는 재생 주소를 CloudFront 서명 URL로 바꿔야 한다 (S3 서명 URL은 CloudFront를 거치면 동작하지 않는다).
- **배포:** AWS Lightsail 1GB 서버 한 대에 Caddy(HTTPS·정적 파일·`/api` 프록시) + Spring Boot + PostgreSQL. 빌드는 GitHub Actions에서 하고 서버에서 빌드하지 않는다 (CPU 버스트 크레딧).
- **백업:** Lightsail 자동 스냅샷 + 매일 `pg_dump` → 백업 전용 S3 버킷 (30일 보관). 백업 작업은 그 버킷에 올리기만 하는 별도 키를 쓴다.
- **비용:** 월 서버비 2만원 이하 (NFR-9). 비용이 늘어나는 선택은 먼저 사용자에게 묻는다.
- 일정이 짧다(1~2주 내 출시). 추측성 추상화·설정·확장 포인트를 만들지 않는다.

## 코드 규칙

### 백엔드
- 패키지는 기능별: `com.bandmanager.{band,member,song,recording,comment,auth}`. 각 패키지 안에 Controller / Service / Repository / Entity / DTO.
- 모든 조회·변경은 band code로 범위를 제한한다 (NFR-1). 다른 밴드의 데이터가 섞이지 않는지 테스트로 확인한다.
- DB 스키마는 Flyway로만 바꾼다: `backend/src/main/resources/db/migration/V{n}__{설명}.sql`. Hibernate는 `ddl-auto: validate`. 이미 커밋된 V 파일은 고치지 않고 새 V 파일을 추가한다.
- 요청 DTO는 Bean Validation으로 검증한다. 엔티티를 API 응답으로 직접 내보내지 않는다.
- 테스트: 도메인 로직은 단위 테스트, API·리포지토리는 Testcontainers 통합 테스트 (NFR-16). DB를 mock하지 않는다.
- 버그 수정은 재현 테스트를 먼저 쓰고 통과시킨다.

### 프론트엔드
- 모바일 우선(360px+), 터치 영역 44px 이상 (NFR-13, 14).
- 디자인: 흰 배경 + 굵은 제목. 본문 Pretendard, 제목 Bagel Fat One. 글자·선·주요 버튼은 남색 `#14235E`, 코발트 `#1A3DB8`은 포인트(내 투표, 재생, 나, 새 것)와 입장 화면 바탕에만. 버튼은 둥근 알약, 카드 대신 남색 1.5px 구분선.
- oxlint 경고 없이 유지한다.

## Git

작업 흐름: **이슈 → 브랜치 → PR → squash merge**. 이슈 하나 = 브랜치 하나 = PR 하나.

- **이슈:** 작업을 시작하기 전에 `gh issue create`로 만든다. 사용자에게 묻지 않고 만들어도 된다. 제목은 PR과 같은 형식, 본문은 `.github/ISSUE_TEMPLATE/task.md` (무엇을 / 관련 요구사항 / 완료 기준).
- **브랜치:** `main`에서 `타입/이슈번호-짧은-설명` (예: `feat/12-song-search`).
- **타입:** `feat` 새 기능, `fix` 버그 수정, `refactor` 동작은 그대로 구조만, `test` 테스트만, `docs` 문서만, `chore` 빌드·설정·하네스·의존성.
- **작업 중 커밋:** squash로 합쳐지므로 형식은 자유. 한국어로 무엇을 했는지 적는다.
- **PR 제목:** `타입: 한국어 요약 (FR-n)` (예: `feat: 곡 검색 (FR-5, 6)`). squash merge하면 이 제목이 main의 커밋 메시지가 되므로 정확하게 쓴다.
- **PR 본문:** `.github/pull_request_template.md`. 첫 줄 `Closes #이슈번호`로 merge 시 이슈를 닫는다.
- **merge:** main은 PR로만 바뀐다. 아래 "멈출 이유"가 하나도 없으면 Claude가 PR을 연 뒤 바로 `gh pr merge --squash --delete-branch`로 merge하고, 무엇을 merge했는지 보고한다. 하나라도 있으면 merge하지 않고 PR만 열어 둔 채 그 이유를 사용자에게 알린다.
  - **merge 전 확인 (모두 통과해야 한다):** 커밋한 뒤 작업 트리가 깨끗한 상태에서 `gh pr merge` 직전에 백엔드 `./gradlew test`, 프론트 `npm run lint`·`npm run build`를 다시 돌린다 (Stop 훅은 커밋된 변경을 보지 않고, CI도 없다). `/code-review` 지적 반영, 화면이 바뀌었으면 브라우저 확인.
  - **사람이 결정할 것:** requirements.md 범위가 바뀜(새 FR, MVP 제외 항목), "지켜야 할 결정"과 다름, 비용이 늘어남(NFR-9), 열린 질문에 답하는 구현, 사용자가 고르지 않은 UX 대안 중 하나를 고름.
  - **위험한 것:** 기존 데이터를 지우거나 바꾸는 마이그레이션, 인증·권한·밴드 격리(NFR-1) 로직 변경, 비밀값·배포·AWS·백업 설정, 되돌리기 어려운 외부 작업, 하네스 변경(`.claude/` 설정·훅, CLAUDE.md의 이 Git 절).
  - **사용자가 알아야 할 것:** 확인하지 못한 부분이 남음(실제 S3, iPhone 등), 고치지 않은 리뷰 지적, Claude가 만들지 않은 변경이 섞임.
  - **배포가 붙으면:** main merge가 운영 서버 배포로 이어지는 워크플로(#16)가 생기면, 이 자동 merge 규칙을 계속 쓸지 사용자에게 다시 묻는다.
- 커밋·push는 사용자가 요청한 작업을 끝내고 PR을 열 때 한다 (위 merge 규칙). 그 밖에는 사용자가 요청할 때만 한다 (이슈 생성은 예외).
- 턴을 끝낼 때 `.claude/hooks/stop-check.sh`(Stop 훅)가 바뀐 쪽의 테스트(backend)·빌드(frontend)를 돌리고, 실패하면 종료를 막는다. 고칠 수 없으면 사용자에게 실패 내용을 알린다.
- 커밋 전에 `.claude/hooks/pre-commit-check.sh`가 프론트엔드 린트를 돌리고, 실패하면 커밋을 막는다. 막히면 원인을 고친다. 훅을 우회하지 않는다 (`--no-verify` 포함).
- `.env`, 키 파일은 커밋하지 않는다. 비밀값은 환경 변수로 주입한다 (`application.yml`의 `${DB_URL:...}` 방식).
