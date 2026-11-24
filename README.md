# Emotion Community

**개인 일기**에는 감정 추론 결과까지 포함해 본인만 볼 수 있는 기록을 남기고, **커뮤니티**에는 공유할 글만 올립니다. 일기와 커뮤니티는 API·화면·권한을 처음부터 분리했습니다.

| 공간 | 설명 |
|------|------|
| **마이페이지** | 본인 일기만 조회·작성·수정·삭제 (로그인 + CSRF, 감정 라벨 포함) |
| **커뮤니티** | 공개 글·댓글 **읽기**는 비로그인 가능, **쓰기·삭제**는 로그인 + CSRF |

감정 분석: **`tojohere/goemotions-ko-xlm-roberta-base`** (28개 세부 감정 → 한국어 이름 저장, `ai/emotion_labels.json`). 예전 7분류(`행복` 등)로 저장된 일기는 조회·집계 시 문자열 그대로 유지됩니다.

---

## 구조 (개발 시)

```mermaid
flowchart LR
  subgraph client [브라우저]
    UI[React + Vite\n:5173]
  end
  subgraph api [Spring Boot\n:8080]
    API[REST + Security\n세션·CSRF·Flyway]
  end
  subgraph data [데이터]
    DB[(MySQL\n:3306\nemotion_community)]
  end
  subgraph ai [선택 기동]
    PY[FastAPI 추론\n:8000]
  end
  subgraph optional [선택 기능]
    S3[(AWS S3)]
    RD[(Redis\n:6380 E2E)]
  end
  UI -->|"/api" 프록시| API
  API --> DB
  API -->|EMOTION_INFERENCE_URL| PY
  API -.->|프로필 + 자격증명| S3
  API -.->|spring.profiles.active=redis| RD
```

| 구성 | 버전·경로 (저장소 기준) |
|------|-------------------------|
| Frontend | React 19, TypeScript, Vite — `myapp/` |
| Backend | Java **25**, Spring Boot **4.1.1** — `backend/pom.xml` |
| AI | Python **3.12** 권장 — `ai/requirements.txt` |
| DB | MySQL (로컬 **3306**, 스키마 `emotion_community`) |

---

## 기본 실행 (Windows PowerShell)

**목표:** 처음 클론한 환경에서 MySQL → Python 추론 → Spring → React 순으로 기동하고, **일기 한 건을 분석·저장**합니다.  
**시작 위치:** 저장소 루트 (`emotion-community`).

### 0. MySQL (개발 DB)

1. MySQL이 `localhost:3306`에서 동작하는지 확인합니다.
2. 개발용 스키마와 계정을 준비합니다 (이름은 환경에 맞게 조정).

```sql
CREATE DATABASE IF NOT EXISTS emotion_community
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
-- 계정·GRANT는 로컬 정책에 맞게 생성
```

Spring Boot **첫 기동 시** Flyway가 `backend/src/main/resources/db/migration` (V1–V9)을 적용합니다.

### 1. 터미널 — Python 감정 추론 (`127.0.0.1:8000`)

```powershell
Set-Location .\ai
py -3.12 -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
python api_server.py
```

- 기본 호스트·포트: `api_server.py`의 `--host 127.0.0.1`, `--port 8000`
- 첫 기동 시 Hugging Face에서 모델 가중치를 내려받을 수 있습니다.

### 2. 터미널 — Spring Boot API (`http://localhost:8080`)

`backend/src/main/resources/application.properties`와 환경 변수:

| 환경 변수 | 설정 키 | 기본·예시 |
|-----------|---------|-----------|
| `DB_URL` | `spring.datasource.url` | `jdbc:mysql://localhost:3306/emotion_community` |
| `DB_USERNAME` | `spring.datasource.username` | `<your-mysql-user>` (기본값 `emotion_kim`) |
| `DB_PASSWORD` | `spring.datasource.password` | **필수** — properties에 기본값 없음 |
| `EMOTION_INFERENCE_URL` | `emotion.inference.base-url` | `http://127.0.0.1:8000` |

`DB_PASSWORD`를 설정하지 않으면 Spring 기동이 즉시 실패하며, 메시지에 필요한 환경 변수 이름만 안내합니다(비밀번호 값은 출력하지 않음).

```powershell
$env:DB_URL = 'jdbc:mysql://localhost:3306/emotion_community'
$env:DB_USERNAME = '<your-mysql-user>'
$env:DB_PASSWORD = '<your-mysql-password>'
Set-Location .\backend
.\mvnw.cmd spring-boot:run
```

백엔드 단위·통합 테스트(`.\mvnw.cmd test`)는 **개발 DB가 아니라** `TEST_DB_*`로만 연결합니다 — [test-mysql-windows.md](backend/docs/test-mysql-windows.md).

기본 프로필: **인메모리 HttpSession** (Redis 불필요).

### 3. 터미널 — React (`http://localhost:5173`)

```powershell
Set-Location .\myapp
npm install
npm run dev
```

`myapp/vite.config.js`가 `/api`를 `http://localhost:8080`으로 프록시합니다.

### 4. 브라우저 — 일기 분석·저장

1. `http://localhost:5173` 접속 → 회원가입 또는 로그인.
2. **마이페이지**에서 일기 본문 입력.
3. **대표 감정 확인** → `POST /api/emotions/analyze` (화면만 갱신, DB 미저장).
4. **분석하고 저장** → `POST /api/diaries` (동일 본문이면 세션 미리보기 캐시로 추론 **1회** — 아래 검증 ② 참고).

---

## 선택 기능

기본 일기·커뮤니티 실행에는 **필요하지 않습니다.**

### S3 게시글 사진 첨부

Spring에 S3 클라이언트가 필요합니다. `application.properties` 키와 환경 변수:

| 환경 변수 | 설정 키 | 예시 (자리표시자) |
|-----------|---------|-------------------|
| `COMMUNITY_POST_IMAGE_BUCKET` | `community.post-image.bucket` | `<your-bucket-name>` |
| `COMMUNITY_POST_IMAGE_REGION` | `community.post-image.region` | `ap-southeast-2` |
| (AWS SDK 기본 체인) | — | `AWS_PROFILE=<your-profile>` 또는 `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` |

로컬 프론트(`http://localhost:5173`)에서 presigned **PUT**이 되려면 버킷 **CORS**에 Origin `http://localhost:5173` (및 필요 시 `127.0.0.1:5173`)이 있어야 합니다.  
참고: 저장소 루트 `scripts/s3-cors-localhost.json`, `scripts/verify-s3-cors-preflight.ps1`.

### Redis 세션 공유 (두 Spring 인스턴스 E2E)

| 항목 | 값 |
|------|-----|
| 테스트용 Redis | `127.0.0.1:6380` — `backend/scripts/start-redis-e2e.ps1` + `redis-e2e.conf` |
| Spring 프로필 | `SPRING_PROFILES_ACTIVE=redis` (`application-redis.properties`, 기본 `REDIS_PORT=6380`) |
| E2E 진단 API | `SPRING_PROFILES_ACTIVE=redis,redis-e2e` → `app.dev-diagnostics=true` |
| 검증 스크립트 | `backend/scripts/verify-redis-session-share.ps1` (기본 A `8081`, B `8082`) |

시스템 Redis가 `6379`에서 돌아가도 E2E는 **6380** 인스턴스를 쓰도록 분리되어 있습니다.

---

## 검증 근거 (수치와 조건)

자동 테스트는 **CI의 빈 MySQL**에서 실행됩니다. Windows에서 `.\mvnw.cmd test`는 [테스트 DB 가이드](backend/docs/test-mysql-windows.md)의 `emotion_community_test`가 필요하며, **CI 통과와 별도**입니다.

### ① 커뮤니티 목록 SQL — 게시글 많을 때 N+1 완화

| | 내용 |
|---|------|
| **관찰** | 공개 게시글 **약 18건**·로그인 뷰어 기준, 목록 1회 조회 시 Hibernate `prepareStatementCount`가 과거 N+1 방식 **약 20회 → 약 4회** 수준으로 줄었음 (개발 DB에서 Hibernate 통계로 측정). |
| **자동 회귀** | `backend/src/test/java/.../CommunityPostListSqlCountTest.java` — `listPublicUsesBoundedStatementCountForViewer`: 테스트 DB에 게시글 **3건 이상** 시드 후 `listPublic` 1회, **`prepareStatementCount ≤ 6`**. |
| **HTTP 수동** | `backend/scripts/measure-list-api.ps1` — `GET /api/community/posts` 지연(게시글 수는 응답 건수로 출력). |

### ② 일기 미리보기 후 저장 — 추론 호출 2→1회

| | 내용 |
|---|------|
| **조건** | 로그인 사용자, 동일 본문으로 `POST /api/emotions/analyze` 후 곧바로 같은 본문으로 `POST /api/diaries`, 미리보기 TTL 내·본문 해시 일치. |
| **기대** | Python 추론 **총 1회** (미리보기 1회, 저장 시 캐시 재사용). |
| **자동 회귀** | `DiaryEmotionPreviewFlowTest#previewThenSaveSameBodyCallsInferenceOnce` (`@MockitoBean`으로 `EmotionInferenceService` 호출 횟수 검증). |
| **HTTP 수동** | `backend/scripts/measure-emotion-preview-save.ps1` — `redis-e2e`가 아닐 때는 dev 카운터 없이 저장 지연만; **redis-e2e** 프로필에서는 `GET /api/dev/emotion-inference-call-count`로 Δ 확인. |

### ③ Redis 두 서버 — 세션·미리보기·로그아웃

| | 내용 |
|---|------|
| **조건** | Redis `127.0.0.1:6380`, Spring A/B 각각 `redis,redis-e2e`, 동일 세션 쿠키로 A에서 로그인·미리보기 후 B에서 같은 본문 저장, B에서 로그아웃. |
| **기대** | 추론 카운터 **ΔA=1, ΔB=0**, 저장 감정 = 미리보기 감정, B 로그아웃 후 A의 `GET /api/auth/me` → **401**. |
| **스크립트** | `backend/scripts/verify-redis-session-share.ps1` |
| **관련 테스트** | `DevDiagnosticsRedisProfileTest` (일반 `redis`만일 때 dev 카운터 **404**), `DevDiagnosticsExposureTest` |

---

## 테스트·CI

| 구분 | 실행 방법 | DB |
|------|-----------|-----|
| **GitHub Actions** | `main` push·PR — workflow `.github/workflows/ci.yml` | Job마다 빈 MySQL 8.4 컨테이너 `emotion_community_test` |
| **Windows 로컬 백엔드** | `backend`에서 `.\mvnw.cmd test` | `emotion_community_test` + `emotion_test` — [test-mysql-windows.md](backend/docs/test-mysql-windows.md) |
| **프론트** | `myapp`에서 `npm run test`, `npm run typecheck`, `npm run build` | 없음 |

`mvn test`는 개발 DB `emotion_community`에 연결하지 않습니다 (`DB_URL`이 있어도 테스트 전용 URL만 사용).

---

## Docker Compose (선택)

Windows에서 Docker Desktop으로 **웹·API·감정 추론·MySQL** 을 한 번에 띄웁니다. 로컬 `3306` / `8080` 과 겹치지 않게 호스트에는 **9080**(기본)만 엽니다.

```powershell
Set-Location .\docker
Copy-Item .env.example .env
# .env 에 DOCKER_* 값 설정 후:
docker compose up --build
```

종료: `docker compose down` · 데이터 유지 재기동: `down` 후 다시 `up --build` · Redis: `--profile redis`  
자세한 내용: **[docker/README.md](docker/README.md)**

---

## 저장소 구조

```
emotion-community/
├── ai/                 # FastAPI 감정 추론 (:8000)
├── backend/            # Spring Boot API (:8080), Flyway, scripts/
├── docker/             # docker-compose, Dockerfile, Docker 전용 README
├── myapp/              # React + Vite (:5173)
├── scripts/            # S3 CORS 등 공용 스크립트
└── .github/workflows/  # CI
```

상세 API·권한 표는 이전 README 절을 참고할 수 있으며, 일기 분석 시퀀스는 `EmotionController` → `EmotionInferenceService` → `ai/api_server.py`, 저장은 `DiaryService`가 담당합니다.