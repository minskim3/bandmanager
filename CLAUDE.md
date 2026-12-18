# bandmanager

대학 밴드 동아리용 **밴드 합주 도우미**. 곡 선정(유튜브 링크 + 이어듣기 + 투표)과 합주 녹음 아카이브(타임스탬프 댓글)를 한곳에서 한다. "녹음 서비스"가 아니다. 녹음은 기능 중 하나다.

## 먼저 읽을 문서

- `docs/requirements.md`: 기능(FR-n)·비기능(NFR-n) 요구사항. **범위 판단의 기준**이다. 여기 없는 기능은 만들지 않고, "MVP 제외" 목록은 건드리지 않는다.
- `docs/design.md`: 도메인 모델, API, 업로드 흐름, 개발 순서. requirements.md와 어긋나면 requirements.md가 우선이고, 어긋난 점을 사용자에게 알린다.
- 커밋 메시지나 PR에 관련 요구사항 ID(FR-11 등)를 적는다.
- 새 FR이나 예외 상황이 많은 FR의 완료 기준은 EARS 형식으로 쓴다 (requirements.md 머리말 참고).

## 구조와 명령어

| 위치 | 스택 | 명령 |
|---|---|---|
| `backend/` | Spring Boot 4.2, Java 21, JPA, PostgreSQL 17 | `./gradlew test`, `./gradlew bootRun` (:8080) |
| `frontend/` | React 19, TypeScript, Vite, oxlint | `npm run lint`, `npm run build`(tsc 포함), `npm run dev` (:5173, `/api` → 8080 프록시) |
| 루트 | docker compose | `docker compose up -d` (로컬 PostgreSQL) |

- 백엔드 테스트는 Testcontainers(postgres:17)를 쓴다. **Docker가 켜져 있어야** 한다.
- 명령은 각 디렉터리 안에서 실행한다 (`cd backend && ./gradlew test`).

## 지켜야 할 결정 (다시 논의하지 않는다)

- **인증:** 초대 링크 + 닉네임 + 기기 멤버 토큰으로 둘러보기·투표·댓글. **카카오 로그인은 합주 기록 업로드·삭제에만** 요구한다 (FR-20~23).
- **곡 추가:** YouTube Data API `search.list`로 검색해서 추가한다. 서비스 전체 하루 100회 한도라서 검색 버튼을 눌렀을 때만 호출하고, API 키는 서버에만 둔다 (FR-5). 재생은 IFrame Player API.
- **업로드:** multipart → 서버 검증 → R2로 스트리밍. presigned URL 아님. m4a/mp3/aac만, 100MB 이하, ffmpeg 변환 없음.
- **저장소:** Cloudflare R2 비공개 버킷, 재생은 짧은 서명 URL.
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
- 디자인: Pretendard, accent `#2F6BEB`, 파랑은 주요 행동과 "새 것" 표시에만. 카드 대신 10px 회색 구분선.
- oxlint 경고 없이 유지한다.

## Git

- 기본 브랜치 `main`. 작업은 `feat/…`, `fix/…`, `chore/…` 브랜치에서 한다.
- 커밋 메시지는 한국어, 첫 줄 요약 + 빈 줄 + `- ` 목록 본문 (기존 커밋 형식).
- **사용자가 요청할 때만** 커밋·push한다.
- 턴을 끝낼 때 `.claude/hooks/stop-check.sh`(Stop 훅)가 바뀐 쪽의 테스트(backend)·빌드(frontend)를 돌리고, 실패하면 종료를 막는다. 고칠 수 없으면 사용자에게 실패 내용을 알린다.
- 커밋 전에 `.claude/hooks/pre-commit-check.sh`가 프론트엔드 린트를 돌리고, 실패하면 커밋을 막는다. 막히면 원인을 고친다. 훅을 우회하지 않는다 (`--no-verify` 포함).
- `.env`, 키 파일은 커밋하지 않는다. 비밀값은 환경 변수로 주입한다 (`application.yml`의 `${DB_URL:...}` 방식).
