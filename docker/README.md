# Docker Compose (Windows)

`origin/main` 기준 한 번에 **웹(nginx) · Spring API · FastAPI 감정 추론 · MySQL** 을 띄웁니다.  
브라우저는 **하나의 주소**(`http://localhost:9080` 기본)만 열면 되고, `/api` 는 nginx가 `api:8080` 으로 전달합니다.

로컬 개발 MySQL(`localhost:3306`)·Windows 자격 증명 모음(`emotion-community` / `emotion_kim`)은 **사용·변경하지 않습니다.** Docker 전용 DB·볼륨만 씁니다.

기존 저장소에 Docker 파일이 없어 이 `docker/` 디렉터리를 새로 추가했습니다. (로컬 Redis E2E는 `backend/scripts/start-redis-e2e.ps1` 등을 Compose Redis 프로필에서 참고 가능합니다.)

---

## 사전 요구 사항

1. **Docker Desktop for Windows** 설치 후 엔진 기동.
2. 터미널에서 확인:

```powershell
docker version
docker compose version
```

3. 작업 디렉터리: **이 폴더** (`emotion-community/docker`).

```powershell
Set-Location <저장소 루트>\docker
Copy-Item .env.example .env
# .env 에 DOCKER_* 비밀번호만 로컬에서 설정 (Git에 커밋하지 않음)
```

---

## 실행 · 종료 · 재기동

| 작업 | 명령 |
|------|------|
| **빌드 + 기동** | `docker compose up --build` |
| **백그라운드** | `docker compose up --build -d` |
| **종료** | `docker compose down` |
| **종료 + DB·모델 볼륨 삭제** | `docker compose down -v` |
| **재기동 (데이터 유지)** | `docker compose down` 후 `docker compose up --build` |

접속: **http://localhost:9080** (`WEB_HOST_PORT` 로 변경 가능)

호스트에 **3306·8080·8000을 게시하지 않습니다** (로컬 Spring/MySQL과 충돌 방지). 필요 시 `docker-compose.yml` 에만 임시 포트 매핑을 추가하세요.

---

## 구성 요약

| 서비스 | 역할 | Compose 이름 |
|--------|------|----------------|
| `web` | Vite 빌드 정적 + `/api` 프록시 | `web` |
| `api` | Spring Boot, Flyway | `api` |
| `emotion` | 28감정 `tojohere/goemotions-ko-xlm-roberta-base` | `emotion` |
| `mysql` | `emotion_community` 빈 DB → Flyway | `mysql` |

- **감정 모델 캐시:** 볼륨 `emotion_hf_cache` (`HF_HOME=/cache/huggingface`). 재기동 시 다시 받지 않습니다.
- **DB 영속:** 볼륨 `mysql_data`. `docker compose down` 만으로는 유지됩니다.

---

## 선택 프로필

### Redis (`redis`)

세션을 Redis에 두는 모드 (`SPRING_PROFILES_ACTIVE=redis`).

`.env` 예:

```env
COMPOSE_PROFILES=redis
SPRING_PROFILES_ACTIVE=redis
REDIS_HOST=redis
REDIS_PORT=6379
```

```powershell
docker compose --profile redis up --build
```

Redis는 호스트 포트를 열지 않고 Compose 네트워크 안에서만 사용합니다.

### S3 (게시글 사진)

기본 Compose만으로도 **일기·사진 없는 커뮤니티 글**은 동작합니다.  
사진 업로드는 AWS 자격 증명과 비공개 버킷이 필요합니다. `.env.example` 의 `COMMUNITY_POST_IMAGE_*` · `AWS_*` 를 설정하거나, 로컬 `~/.aws` 를 컨테이너에 마운트하는 **로컬 override** (`docker-compose.override.yml`, Git 제외)를 사용하세요.  
버킷 CORS·검증 스크립트는 저장소 루트 `scripts/s3-cors-localhost.json`, `scripts/verify-s3-cors-preflight.ps1` 을 참고하되, Docker 웹 Origin은 `http://localhost:9080` 입니다.

---

## 수동 검증 (Docker Desktop 설치 후)

1. `docker compose up --build` — `emotion` 이 처음엔 모델 다운로드로 **수 분** 걸릴 수 있습니다.
2. 브라우저 `http://localhost:9080` → 회원가입 → 로그인 → 마이페이지에서 **분석하고 저장** → 감정 표시 확인.
3. `docker compose down` → 다시 `docker compose up --build` → **같은 계정·일기** 유지 확인 (`mysql_data` 볼륨).
4. Redis: `docker compose --profile redis up --build` 로 기동 확인.

---

## Worktree

이 브랜치는 `infra/docker-compose` worktree (`emotion-community-docker`) 에서 작업합니다. 원본 `emotion-community` 폴더의 미커밋 변경은 건드리지 않습니다.