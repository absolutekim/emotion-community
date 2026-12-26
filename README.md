# Emotion Community

**한국어 일기**를 쓰면 서버가 본문을 분석해 **대표 감정**을 정하고, 결과는 **비공개 일기**로만 저장됩니다. 저장된 감정은 **달력**과 **통계**에서 모아 볼 수 있습니다. **커뮤니티**는 일기와 별도 공간으로, 로그인 후 **글과 사진**을 올리고 댓글을 달 수 있습니다(목록·상세 읽기는 비로그인도 가능).

| 공간 | 하는 일 |
|------|---------|
| **마이페이지** | 일기 작성·수정·삭제, 감정 분석 후 저장, 달력·통계 |
| **커뮤니티** | 공개 글·댓글·사진(S3), 페이지 번호로 목록 이동 |

감정 라벨은 **`tojohere/goemotions-ko-xlm-roberta-base`**로 **28가지 세부 감정**(기쁨·감사·안도 등)을 구분해 저장합니다. 일기 문장에 맞는 표현을 고르기 위해 7분류보다 세분화한 라벨 체계를 씁니다. 예전 7분류(`행복` 등)로 저장된 일기는 조회·집계 시 그대로 표시됩니다.

---

## 실행 방법

**한 번에 띄우기 (권장):** [docker/README.md](docker/README.md) — 브라우저는 `http://localhost:9080` 하나로 접속하고, `/api`는 컨테이너 내부에서 Spring으로 전달됩니다. 새 환경·배포 전 점검은 [docker/deployment-prep.md](docker/deployment-prep.md).

**개발용 (터미널 4개):** MySQL → Python 추론(`ai/`, `:8000`) → Spring Boot(`backend/`, `:8080`) → React(`myapp/`, `:5173`, `/api`는 Vite가 8080으로 프록시).  
`DB_PASSWORD` 등 환경 변수와 Flyway 마이그레이션, 선택 기능(S3·Redis)은 [docker/README.md](docker/README.md)와 아래 **선택 기능**을 참고하세요.

```mermaid
flowchart LR
  subgraph client [브라우저]
    UI[React + Vite]
  end
  subgraph api [Spring Boot]
    API[REST · 세션 · CSRF]
  end
  subgraph data [MySQL]
    DB[(일기 · 커뮤니티)]
  end
  subgraph ai [선택]
    PY[FastAPI 감정 추론]
  end
  UI --> API
  API --> DB
  API --> PY
```

| 구성 | 위치 |
|------|------|
| Frontend | `myapp/` — React 19, TypeScript, Vite |
| Backend | `backend/` — Java 25, Spring Boot 4.1.1 |
| AI | `ai/` — Python 3.12, FastAPI |
| Docker | `docker/` — Compose, nginx |

---

## 선택 기능

- **게시글 사진:** AWS S3 presigned URL. 버킷 CORS에 `5173`·`9080` Origin — [scripts/s3-cors-localhost.json](scripts/s3-cors-localhost.json), [docker/README.md](docker/README.md).
- **Redis 세션:** `spring.profiles.active=redis`, E2E용 Redis `127.0.0.1:6380` — `backend/scripts/verify-redis-session-share.ps1`.

---

## 검증·테스트 (요약)

| 항목 | 확인 내용 |
|------|-----------|
| **CI** | 기본 브랜치 `history-draft-3`의 푸시와 이 브랜치를 대상으로 한 PR에서 Backend(MySQL 8.4 + 전체 `mvn test`)와 Frontend(`npm test`, typecheck, build)를 검증 |
| **일기 미리보기→저장** | 동일 본문이면 추론 1회 재사용 — `DiaryEmotionPreviewFlowTest` |
| **커뮤니티 목록** | 뷰어별 조회 시 SQL `prepareStatement` 상한 회귀 — `CommunityPostListSqlCountTest` |
| **로컬 백엔드 테스트** | 개발 DB가 아닌 `emotion_community_test`만 사용 — [backend/docs/test-mysql-windows.md](backend/docs/test-mysql-windows.md) |

---

## 저장소 구조

```
emotion-community/
├── ai/          # 감정 추론 API
├── backend/     # Spring API, Flyway, 스크립트
├── docker/      # Compose · 실행 안내
├── myapp/       # React UI
└── scripts/     # S3 CORS 등
```
