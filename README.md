# bandmanager

취미 밴드를 위한 곡 선정 · 합주 녹음 아카이브 웹 서비스. 설계는 [docs/design.md](docs/design.md).

## 구조

- `backend/` Spring Boot 4.2, Java 21, PostgreSQL
- `frontend/` React + TypeScript + Vite

## 로컬 실행

```bash
docker compose up -d                 # PostgreSQL
cd backend && ./gradlew bootRun      # http://localhost:8080
cd frontend && npm install && npm run dev   # http://localhost:5173 (/api → 8080 프록시)
```

백엔드 테스트는 Testcontainers를 쓰므로 Docker가 켜져 있어야 한다.
