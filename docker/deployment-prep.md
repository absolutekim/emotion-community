# 배포 전 점검

새 호스트에 올릴 때의 **설정 이름·기동 순서·확인 방법**만 정리합니다. 비밀번호, AWS 키, 프로필 경로 등 **실제 값은 `docker/.env`와 호스트 비밀 저장소에만** 두고 Git·공개 자료에는 넣지 않습니다.

로컬 실행·일상 개발은 [../README.md](../README.md)와 [README.md](README.md)를 먼저 참고하세요.

## 전제

- 브라우저에는 **단일 Origin**만 노출합니다. 로컬 Compose는 nginx `web`이 정적 UI를 제공하고 `/api`를 `api:8080`으로 프록시합니다 ([docker-compose.yml](docker-compose.yml)).
- 서비스: `mysql`, `emotion`, `api`, `web`, (선택) `redis` (`profiles: [redis]`).

## 설정 이름 (`docker/.env`)

[`.env.example`](.env.example)와 동일한 이름을 씁니다.

| 변수 | 용도 | 로컬 Docker | 배포(공개 URL·HTTPS 확정 후) |
|------|------|-------------|------------------------------|
| `DOCKER_MYSQL_ROOT_PASSWORD` | MySQL root | `.env`에 로컬 전용 값 | 강한 전용 값·관리형 DB면 호스트만 변경 |
| `DOCKER_DB_USERNAME` / `DOCKER_DB_PASSWORD` | 앱 DB 계정 | Compose 기본 `emotion_docker` | 배포 DB 전용 계정 |
| `WEB_HOST_PORT` | 웹 포트 (`127.0.0.1:포트:80`) | 기본 `9080` | 보통 443 앞 리버스 프록시; 포트 바인딩 정책 검토 |
| `COMPOSE_PROFILES` | Redis 프로필 활성화 | `redis` (선택) | Redis 사용 시 동일 |
| `SPRING_PROFILES_ACTIVE` | Spring 프로필 | `redis` (선택) | 세션 저장소에 맞게 |
| `REDIS_HOST` / `REDIS_PORT` | Redis | `redis` / `6379` (Compose 내부) | 관리형 Redis 호스트·포트·TLS |
| `COMMUNITY_POST_IMAGE_*`, `AWS_*` | S3 presigned | 선택([docker/README.md](README.md) S3 절) | 배포 버킷·리전·IAM; **이번 작업 범위 밖** |

API 컨테이너는 Compose에서 `EMOTION_INFERENCE_URL=http://emotion:8000` 등을 기본 주입합니다. 배포 시에도 UI와 API는 **같은 공개 Origin** 뒤에 두는 구성을 권장합니다.

## 로컬에서 검증한 절차

`docker` 디렉터리에서 `.env`를 준비한 뒤(예: [`.env.example`](.env.example) 복사):

1. **한 번에 기동(권장):** `docker compose up --build -d`  
   - `mysql` → healthcheck `mysqladmin ping` 통과 후 `api` 기동  
   - `emotion` → healthcheck `curl http://127.0.0.1:8000/docs` (첫 기동 시 모델 다운로드로 **수 분**)  
   - `redis` 사용 시: `.env`에 `COMPOSE_PROFILES=redis`, `SPRING_PROFILES_ACTIVE=redis` 후 `docker compose --profile redis up --build -d`
2. **UI·API만 갱신:** 소스 변경 후 `docker compose build api web` → `docker compose up -d --force-recreate api web` (**실행 중 컨테이너에 dist 복사 없음**).
3. **접속:** `http://localhost:9080` — 게스트 커뮤니티 조회, 가입·로그인, 일기 **분석하고 저장**, 프로필 **오늘의 감정 공개**, 글·댓글, 로그아웃.
4. **볼륨:** `mysql_data`, `emotion_hf_cache`는 `docker compose down`만으로 유지. `down -v`는 데이터 삭제.

단계별 기동이 필요하면: `up -d mysql` → healthy → `up -d emotion` → healthy → (redis 프로필) → `up -d api web`. 의존성은 [docker-compose.yml](docker-compose.yml)의 `depends_on`과 동일합니다.

## 헬스체크·기동 확인

| 서비스 | Compose / 확인 방법 |
|--------|---------------------|
| `mysql` | healthcheck: `mysqladmin ping` |
| `emotion` | healthcheck: `GET /docs` (컨테이너 내부 `:8000`) |
| `api` | 별도 healthcheck 없음 — 로그 `Started EmotionCommunityApiApplication` |
| `web` | `GET http://localhost:<WEB_HOST_PORT>/` → HTTP 200 (SPA; 클라이언트 404는 별도) |
| `redis` | 프로필 사용 시 컨테이너 Running; API가 `REDIS_HOST`로 연결 |

## Flyway 적용 상태

API 컨테이너 로그(`docker compose logs api`)에서 예:

- `Successfully validated … migrations`
- `Current version of schema …` (이미 적용된 DB)
- 신규 DB: `Migrating schema … to version "…"`

스키마 최신 버전은 마이그레이션 파일 기준으로 확인합니다(로컬 검증 시 **v16**까지 적용된 상태를 확인함). 배포 DB는 **백업 후** 최초 API 기동으로 마이그레이션만 수행하는 것을 권장합니다.

## 로컬 vs 배포 — 세션·CSRF·S3 CORS

아래는 **공개 배포·AWS 콘솔 변경을 하지 않는** 전제에서, 나중에 조정할 항목만 구분합니다.

| 항목 | 로컬 Docker(검증됨) | HTTPS·실제 배포 주소 확정 후 |
|------|---------------------|------------------------------|
| 브라우저 Origin | `http://localhost:9080` 단일 (nginx가 UI+`/api`) | `https://<도메인>` 단일 Origin 유지 |
| 세션 쿠키 | localhost, HTTP | `Secure`, `SameSite`, **쿠키 Domain**을 공개 호스트에 맞게 |
| CSRF | UI와 `/api` 동일 Origin | 프록시 뒤에서도 **하나의 공개 Origin**; CSRF 토큰·헤더 경로 유지 |
| Redis 세션 | Compose 네트워크 `redis:6379` | 관리형 Redis URL·인증·TLS |
| S3 CORS | [`scripts/s3-cors-localhost.json`](../scripts/s3-cors-localhost.json) (`9080`, `5173`) | 버킷 CORS에 **배포 Origin 추가** (AWS 변경은 별도 작업) |
| 감정 추론 | `http://emotion:8000` (내부) | 동일 VPC/내부 URL·타임아웃 정책 |

## S3·스모크 한계

- **텍스트만 커뮤니티·일기·감정 공개**는 S3 없이 로컬에서 검증 가능([docker/README.md](README.md)과 동일).
- **게시글 사진**은 버킷 CORS·자격 증명이 맞을 때만 브라우저 PUT·표시까지 실검증. 없으면 사진 없이 스모크.
- **공개 호스팅·TLS·DNS·AWS 리소스 변경**은 본 문서 범위 밖입니다.