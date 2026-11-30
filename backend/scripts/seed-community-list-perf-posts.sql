-- 1000 community posts for list pagination perf (login: community_list_perf / password12 BCrypt from Spring tests).
-- Run against isolated test DB or dev DB when dedicated perf user is acceptable.

SET @login_id := 'community_list_perf';

INSERT INTO users (login_id, password_hash, nickname, created_at)
SELECT @login_id, (SELECT password_hash FROM users ORDER BY id ASC LIMIT 1), 'LIST_PERF', UTC_TIMESTAMP(3)
WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.login_id = @login_id);

SET @uid := (SELECT id FROM users WHERE login_id = @login_id LIMIT 1);

DELETE FROM community_posts WHERE title LIKE 'LIST_PERF_%' AND user_id = @uid;

INSERT INTO community_posts (user_id, title, body, created_at)
WITH RECURSIVE seq AS (
  SELECT 1 AS n
  UNION ALL
  SELECT n + 1 FROM seq WHERE n < 1000
)
SELECT
  @uid,
  CONCAT('LIST_PERF_', LPAD(n, 4, '0')),
  'pagination perf seed',
  DATE_SUB(UTC_TIMESTAMP(3), INTERVAL n SECOND)
FROM seq;