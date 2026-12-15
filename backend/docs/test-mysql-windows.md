# Windows: 테스트 전용 MySQL (`emotion_community_test`)

개발 DB `emotion_community`와 **분리된** 스키마에서만 `.\mvnw.cmd test`가 실행됩니다.
`IsolatedTestDatabaseEnvironmentPostProcessor`가 `TEST_DB_URL`의 DB 이름이 `emotion_community_test`인지 검사합니다.

## 권장: Docker 컨테이너 (3307)

로컬에서 `emotion-community-mysql-test` 컨테이너가 **3307→3306**으로 떠 있는 경우(기본):

```powershell
cd backend
$env:TEST_DB_URL = 'jdbc:mysql://127.0.0.1:3307/emotion_community_test'
$env:TEST_DB_USERNAME = 'emotion_test'
$env:TEST_DB_PASSWORD = '<컨테이너에 설정한 MYSQL_PASSWORD>'
.\mvnw.cmd test
```

컨테이너 상태 확인:

```powershell
docker ps --filter name=emotion-community-mysql-test
```

포트가 `0.0.0.0:3307->3306/tcp`인지 확인합니다.
기본 `application.properties`의 `localhost:3306`은 **호스트에 MySQL이 3306으로 직접 떠 있을 때**만 맞습니다. Docker 전용 DB만 쓰는 경우 **3307을 반드시 지정**하세요.

## 호스트 MySQL (3306)

mysql 클라이언트로 root 접속 후 최초 1회:

```sql
CREATE DATABASE IF NOT EXISTS emotion_community_test
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'emotion_test'@'localhost' IDENTIFIED BY '<비밀번호>';
GRANT ALL PRIVILEGES ON emotion_community_test.* TO 'emotion_test'@'localhost';
FLUSH PRIVILEGES;
```

```powershell
$env:TEST_DB_URL = 'jdbc:mysql://127.0.0.1:3306/emotion_community_test'
$env:TEST_DB_USERNAME = 'emotion_test'
$env:TEST_DB_PASSWORD = '<비밀번호>'
.\mvnw.cmd test
```

## 매번 테스트 (환경 변수 설정 후)

```powershell
cd backend
.\mvnw.cmd test
```

Flyway가 테스트 DB에 마이그레이션을 적용한 뒤 전체 테스트가 실행됩니다.

## 연결 오류 시

1. `TEST_DB_URL` / `TEST_DB_USERNAME` / `TEST_DB_PASSWORD`가 테스트 DB를 가리키는지 확인
2. `DB_URL`(개발 DB)과 혼동하지 않음 — 테스트는 `TEST_*`만 사용
3. Docker Desktop·daemon 실행 여부
4. `emotion_community_test` 스키마 이름 일치 여부

자격 증명을 로그에 남기지 말고, 터미널 세션에만 `TEST_*`를 설정하세요.

## `Too many connections` (전체 `mvn test`)

**원인:** Spring Test는 `@SpringBootTest` 속성 조합마다 ApplicationContext를 캐시합니다. 컨텍스트마다 HikariCP 풀(기본 최대 10)이 생기며, Docker MySQL의 `max_connections`(종종 151 전후)를 한 JVM 안에서 여러 컨텍스트가 합쳐 고갈할 수 있습니다. Surefire는 이미 `forkCount=1`, `reuseForks=true`입니다(프로세스 병렬 아님).

**조치(테스트 전용, 운영 `application.properties` 무관):** `src/test/resources/application.properties`에서

- `spring.datasource.hikari.maximum-pool-size=2`
- `spring.datasource.hikari.minimum-idle=0`
- `spring.test.context.cache.maxSize=12`

컨텍스트당 동시 DB 연결을 줄이고, 오래된 테스트 컨텍스트 캐시를 더 빨리 비웁니다.

## Redis `SessionRepository` 통합 테스트 (선택)

`RedisSessionRepositoryBeanIntegrationTest`는 호스트에서 Docker Redis에 붙을 때 컨테이너 IP가 필요할 수 있습니다.

```powershell
$env:REDIS_HOST = (docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' emotion-community-redis-1)
$env:REDIS_PORT = '6379'
# 위 TEST_DB_* 설정 후
.\mvnw.cmd test "-Dtest=RedisSessionRepositoryBeanIntegrationTest"
```

Redis가 없으면 해당 테스트 클래스만 실행하지 않으면 됩니다. 일반 `mvn test`는 `spring.session.store-type=none`이라 Redis 없이 통과합니다.