# Docker Compose (Windows)

기본 브랜치 `history-draft-3`에서 Docker Compose로 **웹(nginx) · Spring API · FastAPI 감정 추론 · MySQL**을 한 번에 띄웁니다.

브라우저는 **하나의 주소**(`http://localhost:9080` 기본)만 열면 되고, `/api` 는 nginx가 `api:8080` 으로 전달합니다. 웹 포트는 **이 PC 시연용**으로 `127.0.0.1`에만 바인딩됩니다 (`127.0.0.1:${WEB_HOST_PORT:-9080}:80`).

로컬 개발 MySQL(`localhost:3306`)·Windows Credential Vault 등 **호스트 DB 자격 증명은 사용·변경하지 않습니다.** Docker 전용 DB·볼륨만 씁니다.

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
사진 업로드는 **비공개 S3 버킷**과 AWS 자격 증명이 필요합니다. 브라우저 presigned **PUT**은 버킷 **CORS**에 현재 웹 Origin이 있어야 합니다 (Docker: `http://localhost:9080`, Vite 로컬: `5173` — [`scripts/s3-cors-localhost.json`](../scripts/s3-cors-localhost.json)).

#### 1) 버킷·리전 (`docker/.env`)

Git에 커밋하지 않는 `docker/.env`에 버킷 이름·리전만 넣습니다 (비밀키는 넣지 않아도 됨).

```env
COMMUNITY_POST_IMAGE_BUCKET=your-private-bucket
COMMUNITY_POST_IMAGE_REGION=ap-southeast-2
AWS_REGION=ap-southeast-2
```

#### 2) AWS CLI 프로필을 API 컨테이너에 연결 (권장)

호스트에서 이미 `aws configure --profile <이름>` 으로 쓰는 프로필이 있으면, **Git에 올리지 않는** `docker/docker-compose.override.yml` 로 AWS 설정 폴더를 컨테이너에 **읽기 전용(`:ro`)** 마운트합니다.

```yaml
services:
  api:
    environment:
      AWS_PROFILE: your-aws-profile
      AWS_SDK_LOAD_CONFIG: "1"
    volumes:
      - ${USERPROFILE}/.aws:/root/.aws:ro
```

`${USERPROFILE}` 은 Windows 사용자 홈 아래 `.aws` 폴더입니다. Linux/macOS 예: `~/.aws:/root/.aws:ro` (동일하게 **`:ro`**).

적용 후 API만 다시 만들면 됩니다.

```powershell
docker compose up -d --no-deps --force-recreate api
```

환경 변수로 `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` (및 필요 시 `AWS_SESSION_TOKEN`)를 `docker/.env`에 넣는 방식도 가능합니다. **값은 저장소·채팅에 넣지 마세요.**

#### 3) CORS·검증

1. S3 콘솔 → 버킷 → **Permissions → CORS**에 [`scripts/s3-cors-localhost.json`](../scripts/s3-cors-localhost.json) 내용을 반영합니다 (5173·9080 Origin 포함).
2. 스택 기동 후:

```powershell
..\scripts\verify-s3-cors-preflight.ps1 `
  -ApiBase http://localhost:9080 `
  -Origin http://localhost:9080 `
  -LoginId <테스트_아이디> `
  -Password '<비밀번호>'
```

`OPTIONS` 가 **200** 이고 `Access-Control-Allow-Origin` 이 요청 Origin과 맞으면 브라우저에서 사진 첨부 PUT이 가능합니다.

커뮤니티 글쓰기에서 사진 선택 → S3 PUT → 글 등록 → 상세 새로고침 후 이미지 표시는 **`http://localhost:9080`** 에서 검증했습니다 (Origin·`-ApiBase`·브라우저 접속 주소를 동일하게 맞추세요).

---

## 수동 검증 (Docker Desktop 설치 후)

1. `docker compose up --build` — `emotion` 이 처음엔 모델 다운로드로 **수 분** 걸릴 수 있습니다.
2. 브라우저 `http://localhost:9080` → 회원가입 → 로그인 → 마이페이지에서 **분석하고 저장** → 감정 표시 확인.
3. `docker compose down` → 다시 `docker compose up --build` → **같은 계정·일기** 유지 확인 (`mysql_data` 볼륨).
4. Redis: `docker compose --profile redis up --build` 로 기동 확인.

---
