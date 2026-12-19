# bandmanager 설계 (MVP)

대학 밴드 동아리용 밴드 합주 도우미. 곡 선정(검색 + 듣기 + 투표)과 합주 기록 아카이브(타임스탬프 댓글)를 한곳에서 한다.

범위와 완료 기준은 [requirements.md](requirements.md)가 기준이다. 이 문서와 어긋나면 requirements.md를 따른다.

## 도메인 모델

```
Band          id, code(초대 링크용 랜덤 문자열), name, createdAt
 ├ Member     id, bandId, nickname, session, tokenHash, accountId(nullable), createdAt
 │              -- (bandId, nickname) unique, (bandId, accountId) unique
 └ Song       id, bandId, youtubeVideoId, title, artist, status(CANDIDATE | SELECTED),
              submittedBy(memberId), createdAt
     ├ Vote       id, songId, memberId              -- (songId, memberId) unique
     └ Recording  id, songId, type(AUDIO | VIDEO_LINK), fileKey | videoUrl,
                  rehearsalDate, location(nullable), uploadedBy(memberId), createdAt
         └ Comment  id, recordingId, memberId, content, seconds, createdAt

Account       id, kakaoId(unique), kakaoNickname, createdAt
```

- `Band.code`는 base62 10자 이상의 랜덤 값이다 (NFR-1).
- **Member**는 밴드 안의 닉네임 사용자다. 초대 링크로 입장하면 만들어지고, 기기에 멤버 토큰을 준다. DB에는 토큰의 해시만 둔다. 투표·댓글의 본인 확인은 멤버 토큰으로 한다 (NFR-2).
- **Account**는 카카오 로그인 사용자다. 합주 기록을 올리거나 지울 때만 필요하다 (FR-21). 밴드마다 Member 1명에 연결된다 (FR-22).
- **Song**에는 영상 ID와 멤버가 입력한 곡 제목·아티스트만 저장한다. 영상 제목·썸네일은 저장하지 않고 보여줄 때 YouTube에서 받아온다 (FR-5.7, NFR-17).
- 테이크 번호는 저장하지 않는다. 같은 곡·같은 합주 날짜의 녹음을 올린 순서로 세어 응답할 때 계산한다 (FR-13).
- 스키마는 Flyway 마이그레이션(`db/migration/V{n}__*.sql`)으로만 바꾼다.

## 인증

| 대상 | 수단 | 쓰는 곳 |
|---|---|---|
| 멤버 | `X-Member-Token` 헤더 (기기 localStorage에 저장) | 둘러보기 외 모든 밴드 API: 곡 추가, 투표, 확정, 댓글 |
| 계정 | 카카오 OAuth 후 세션 쿠키 (HttpOnly·Secure·SameSite=Lax) | 합주 기록 업로드·삭제, 계정 연결, 로그아웃·탈퇴 |

계정 연결 흐름 (FR-21, 22):

```
"합주 녹음 올리기" → 세션 없음 → 로그인 화면(/login?returnTo=업로드 화면) → 카카오 로그인 버튼
→ /api/auth/kakao/login?returnTo=… → 카카오 → /api/auth/kakao/callback → Account 찾거나 만들기, 세션 발급 → returnTo로 이동
콜백 실패(state 불일치, 카카오 통신 실패) → /login?error=1&returnTo=… 로 보내 "다시 로그인해 주세요" 안내
→ 프론트가 POST /api/bands/{code}/members/me/account 호출
   - 이 밴드에 연결된 멤버가 없음  → 지금 멤버와 연결 (FR-22.1)
   - 이 밴드의 다른 멤버와 연결됨  → 그 멤버의 새 토큰을 돌려줌, 프론트가 기기 토큰 교체 (FR-22.2)
   - 지금 멤버가 다른 계정과 연결됨 → 409 (FR-22.3)
```

## API

모든 밴드 데이터는 `/api/bands/{code}` 아래에 둔다. 다른 밴드의 ID로 요청하면 404를 돌려준다 (NFR-1).

| Method | Path | 인증 | 설명 | FR |
|---|---|---|---|---|
| POST | `/api/bands` | - | 밴드 생성 → `code` | 1 |
| GET | `/api/bands/{code}` | - | 밴드 정보 | 2 |
| POST | `/api/bands/{code}/members` | - | 닉네임·세션으로 입장 → 멤버 토큰 | 3 |
| GET | `/api/bands/{code}/members` | 멤버 | 멤버 목록 (입장 순서, 세션 포함) | 24 |
| GET | `/api/bands/{code}/members/me` | 멤버 | 내 멤버 정보 (기기 토큰 확인) | 4 |
| GET | `/api/bands/{code}/youtube-search?q=` | 멤버 | 유튜브 영상 검색 (최대 10개) | 5 |
| GET | `/api/bands/{code}/songs?status=` | 멤버 | 곡 목록 (득표수, 내 투표 여부, 영상 제목·썸네일) | 5, 8, 10 |
| POST | `/api/bands/{code}/songs` | 멤버 | 후보곡 추가 (`videoId`, `title`, `artist`) | 5 |
| PATCH | `/api/bands/{code}/songs/{songId}` | 멤버 | 합주곡으로 확정 | 9 |
| PUT / DELETE | `/api/bands/{code}/songs/{songId}/vote` | 멤버 | 투표 / 취소 | 8 |
| GET | `/api/bands/{code}/songs/{songId}/recordings` | 멤버 | 합주 기록 (날짜별 묶음, 테이크 번호) | 13 |
| POST | `/api/bands/{code}/songs/{songId}/recordings` | 계정 | 녹음 업로드 (multipart) | 11 |
| POST | `/api/bands/{code}/songs/{songId}/video-links` | 계정 | 영상 링크 등록 (JSON) | 12 |
| GET | `/api/bands/{code}/recordings/recent` | 멤버 | 최근 녹음 4개와 마지막 댓글 | 14 |
| GET | `/api/bands/{code}/recordings/{id}/play-url` | 멤버 | 녹음 재생용 서명 URL | 15 |
| DELETE | `/api/bands/{code}/recordings/{id}` | 계정 | 내가 올린 기록 삭제 (파일 포함) | 16 |
| GET | `/api/bands/{code}/recordings/{id}/comments` | 멤버 | 댓글 목록 (재생 위치순) | 18 |
| POST | `/api/bands/{code}/recordings/{id}/comments` | 멤버 | 댓글 작성 (`content`, `seconds`) | 17 |
| DELETE | `/api/bands/{code}/comments/{id}` | 멤버 | 내 댓글 삭제 | 19 |
| POST | `/api/bands/{code}/members/me/account` | 멤버 + 계정 | 지금 멤버와 카카오 계정 연결 | 22 |
| GET | `/api/auth/kakao/login`, `/api/auth/kakao/callback` | - | 카카오 로그인 | 20 |
| POST | `/api/auth/logout` | 계정 | 로그아웃 | 23 |
| DELETE | `/api/auth/me` | 계정 | 탈퇴 (카카오 연결 끊기, 계정 삭제) | 23 |

## 유튜브 연동

- 검색: `search.list` (`type=video`, `videoEmbeddable=true`, `maxResults=10`). 서비스 전체 하루 100회 한도라서 검색 버튼을 눌렀을 때만 호출하고, IP별 요청 제한을 둔다 (FR-5, NFR-5).
- 한도 초과 응답을 받으면 429와 안내 문구를 돌려준다 (FR-5.5).
- 영상 제목·썸네일: 곡 목록을 줄 때 `videos.list`로 최대 50개씩 묶어 받아온다. 일반 한도(하루 10,000 단위)를 쓴다.
- API 키는 서버 환경 변수로만 주입한다 (NFR-5).
- 재생: 프론트에서 IFrame Player API. 곡이 끝나면 멈추고 다음 곡은 멤버가 넘긴다 (FR-7.2). 재생하는 동안 플레이어를 화면에 보여준다 (FR-7.7, NFR-17).

## 파일 업로드

```
[React] multipart 업로드 (진행률 표시)
→ [Spring] 세션 확인 → 확장자·Content-Type·파일 시그니처 검사, 100MB 초과 거부 (NFR-3)
→ getInputStream()으로 S3 비공개 버킷에 스트리밍
→ Recording 저장. 저장이 실패하면 S3 파일을 지운다 (NFR-11)
```

- 허용 형식: m4a, mp3, aac. 변환(ffmpeg)은 하지 않는다.
- 업로드 상한 100MB (합주 녹음 1시간 ≈ 60MB 기준), `application.yml`에 설정.
- 재생: `play-url`이 S3 presigned URL을 발급하고, 브라우저가 S3에서 직접 받는다 (NFR-4).
- 삭제: Recording을 지우고 S3 파일도 지운다 (FR-16).
- 서버는 AWS SDK의 S3 클라이언트로 접근한다. Lightsail은 IAM 역할을 붙일 수 없어서, **녹음 버킷만** 읽고 쓰고 지우는 IAM 사용자의 액세스 키를 환경 변수로 넣는다.
- 테스트와 로컬 실행은 S3 호환 컨테이너(Testcontainers)를 쓴다.

## 배포

```
도메인 → Lightsail 1GB (서울, 고정 IP)
          ├ Caddy: HTTPS(Let's Encrypt), 프론트 정적 파일, /api → Spring Boot
          ├ Spring Boot
          └ PostgreSQL 17
녹음 → S3 녹음 버킷 (서울, 비공개)
백업 → S3 백업 버킷 (서울, 비공개, 버전 관리, 30일 수명 주기)
```

- main에 merge되면 GitHub Actions가 테스트 → 빌드 → 서버 배포 (NFR-16). 서버에서는 빌드하지 않는다. Lightsail CPU는 버스트 방식이라 빌드가 크레딧을 다 쓴다.
- 비용(월, 1달러 1,450원 가정): 서버 $7 + 도메인 약 1,500원 + S3 수백 원. 재생 트래픽 매달 100GB까지 무료 (NFR-9). 메모리가 모자라면 2GB($12)로 올린다.
- 트래픽이 매달 100GB를 넘으면 녹음 버킷 앞에 CloudFront(매달 1TB 무료)를 붙인다. 버킷은 OAC로 CloudFront에만 열고, `play-url`은 S3 presigned URL 대신 **CloudFront 서명 URL**(키 그룹)을 발급하도록 바꾼다. S3 presigned URL은 CloudFront를 거치면 서명이 맞지 않는다 (NFR-4).
- 백업: Lightsail 자동 스냅샷(7개) + 매일 새벽 `pg_dump` → **백업 버킷** (NFR-11). 30일 지나면 수명 주기 규칙으로 삭제하는데, 이 규칙은 백업 버킷에만 건다 (녹음 버킷에 걸면 녹음이 지워진다). 백업이 실패하면 알림.
- 백업 작업은 백업 버킷에 **올리기(PutObject)만** 되는 별도 키를 쓴다. 서버 키가 새어도 백업을 지울 수 없게 하고, 버전 관리로 덮어쓰기에도 이전 파일이 남게 한다.
- 헬스 체크와 장애 알림은 외부 무료 감시 서비스로 (NFR-10).

## 운영 지표 (처음부터 로깅)

방 생성 수, 곡 검색 수(한도 대비), 곡 등록 수, 투표 수, 녹음 업로드 수, 댓글 수, 녹음 재생 수, 두 번째 방문한 밴드 비율.

## 개발 순서

곡 선정과 녹음 아카이브를 함께, 최대한 빨리 만든다.

1. 공통 기반: 밴드 / 입장(멤버 토큰) / 곡
2. 동시에 진행
   - 곡 선정: 검색, 듣기, 투표, 합주곡 확정
   - 녹음 아카이브: 카카오 로그인 / 녹음 업로드 / 재생 / 타임스탬프 댓글
3. 개인정보처리방침·이용약관 페이지, 배포, 모니터링, 지표 로깅
4. 배포 직후: YouTube 검색 한도 증가 신청 (NFR-17)
