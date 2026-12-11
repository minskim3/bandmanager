# bandmanager 설계 (MVP)

취미 밴드를 위한 웹 서비스. 카톡에 흩어지는 합주 녹음을 곡별로 모으고, 곡 선정을 한 화면에서 끝낸다.

## MVP 범위

| 포함 | 제외 (출시 후 반응 보고 결정) |
|---|---|
| 밴드 방 생성, 링크로 입장 (로그인 없음, 닉네임만) | 회원가입 / 로그인 |
| 곡 등록 (유튜브 링크), 이어 듣기, 투표 | 음원 검색 |
| 녹음 업로드 (음성 파일), 영상은 링크 | 영상 파일 업로드 |
| 녹음별 타임스탬프 댓글 | 합주 일정 조율 |
| 녹음의 합주 장소 (선택 입력) | 합주실 찾기 / 사운드 미리듣기 |

## 도메인 모델

```
Band          id, code(초대 링크용 랜덤 문자열), name, createdAt
 └ Song       id, bandId, title, artist, youtubeUrl, status(CANDIDATE | SELECTED), submittedBy, createdAt
     ├ Vote       id, songId, nickname            -- (songId, nickname) unique
     └ Recording  id, songId, type(AUDIO | VIDEO_LINK), fileKey | videoUrl,
                  rehearsalDate, location(nullable), uploadedBy, createdAt
         └ Comment  id, recordingId, nickname, content, seconds(nullable), createdAt
```

- 로그인이 없으므로 `Band.code`가 곧 접근 권한이다. 추측할 수 없는 길이의 랜덤 값을 쓴다.
- 닉네임은 브라우저에 저장한다. 다른 사람 닉네임으로 쓸 수 있다는 한계는 MVP에서 감수한다.

## API

| Method | Path | 설명 |
|---|---|---|
| POST | `/api/bands` | 밴드 생성 → `code` 반환 |
| GET | `/api/bands/{code}` | 밴드 정보 |
| GET | `/api/bands/{code}/songs` | 곡 목록 (득표수 포함) |
| POST | `/api/bands/{code}/songs` | 곡 등록 |
| PATCH | `/api/songs/{id}` | 상태 변경 (후보 → 선정) |
| POST / DELETE | `/api/songs/{id}/votes` | 투표 / 취소 |
| GET | `/api/songs/{id}/recordings` | 곡의 녹음 목록 |
| POST | `/api/songs/{id}/recordings` | 녹음 업로드 (multipart) 또는 영상 링크 등록 (JSON) |
| GET | `/api/recordings/{id}/comments` | 댓글 목록 (재생 시점순) |
| POST | `/api/recordings/{id}/comments` | 댓글 작성 (`seconds` 선택) |

## 파일 업로드

```
[React] multipart 업로드 → [Spring] 형식·용량 검증 → getInputStream()으로 R2에 스트리밍 → Recording 저장
재생은 R2 URL에서 직접 (서버를 거치지 않음)
```

- 업로드 상한 100MB (합주 녹음 1시간 ≈ 60MB 기준), `application.yml`에 설정.
- 스토리지는 Cloudflare R2 (S3 호환, egress 무료).

## 운영 지표 (처음부터 로깅)

방 생성 수, 곡 등록 수, 투표 수, 녹음 업로드 수, 댓글 수, 녹음 재생 수, 두 번째 방문한 밴드 비율.

## 개발 순서

1. 녹음 아카이브: 밴드 / 곡 / 녹음 업로드 / 타임스탬프 댓글 (12/26 공연 전 본인 밴드에서 사용)
2. 곡 선정: 이어 듣기, 투표
3. 배포, 모니터링, 지표 로깅
