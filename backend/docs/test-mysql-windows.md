# Windows: 테스트 전용 MySQL (`emotion_community_test`)

개발 DB `emotion_community`와 분리된 스키마에서 `.\mvnw.cmd test`가 실행됩니다.

## 최초 1회 (mysql 클라이언트, root)

```sql
CREATE DATABASE IF NOT EXISTS emotion_community_test
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'emotion_test'@'localhost' IDENTIFIED BY 'emotion_test';
GRANT ALL PRIVILEGES ON emotion_community_test.* TO 'emotion_test'@'localhost';
FLUSH PRIVILEGES;
```

## 매번 테스트

```powershell
cd backend
.\mvnw.cmd test
```

Flyway가 빈 DB에 마이그레이션을 적용한 뒤 전체 테스트가 실행됩니다.

## 연결 오류 시

환경 변수로 덮어쓸 수 있습니다.

```powershell
$env:TEST_DB_URL = 'jdbc:mysql://localhost:3306/emotion_community_test'
$env:TEST_DB_USERNAME = 'emotion_test'
$env:TEST_DB_PASSWORD = 'emotion_test'
.\mvnw.cmd test
```

`DB_URL`이 개발 DB를 가리켜도 테스트는 위 `TEST_*` 값(또는 기본값)만 사용합니다.