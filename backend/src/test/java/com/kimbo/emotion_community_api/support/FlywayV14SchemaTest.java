package com.kimbo.emotion_community_api.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = { "spring.session.store-type=none" })
class FlywayV14SchemaTest {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	/**
	 * V14 on the already-migrated {@code emotion_community_test} schema (typical local Docker @3307).
	 * Empty-schema full migration is covered by Flyway on first test context startup; production-like
	 * V13→V14 upgrade is validated on the Docker {@code emotion_community} DB when the API image starts.
	 */
	@Test
	void v14ColumnsAndTablesPresent() {
		assertColumnNullable("community_posts", "user_id", true);
		assertColumnExists("community_posts", "author_withdrawn");
		assertColumnNullable("community_post_comments", "user_id", true);
		assertColumnExists("community_post_comments", "author_withdrawn");
		assertTableExists("s3_pending_object_deletes");
		List<Map<String, Object>> indexes = jdbcTemplate.queryForList(
				"SHOW INDEX FROM s3_pending_object_deletes WHERE Key_name = 'uq_s3_pending_object_deletes_key'");
		assertThat(indexes).isNotEmpty();
		assertThat(flywayVersionApplied("14")).isTrue();
	}

	private void assertColumnExists(String table, String column) {
		Integer count = jdbcTemplate.queryForObject(
				"""
				SELECT COUNT(*) FROM information_schema.COLUMNS
				WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?
				""",
				Integer.class,
				table,
				column);
		assertThat(count).isEqualTo(1);
	}

	private void assertColumnNullable(String table, String column, boolean nullable) {
		String isNullable = jdbcTemplate.queryForObject(
				"""
				SELECT IS_NULLABLE FROM information_schema.COLUMNS
				WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?
				""",
				String.class,
				table,
				column);
		assertThat(isNullable).isEqualTo(nullable ? "YES" : "NO");
	}

	private void assertTableExists(String table) {
		Integer count = jdbcTemplate.queryForObject(
				"""
				SELECT COUNT(*) FROM information_schema.TABLES
				WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?
				""",
				Integer.class,
				table);
		assertThat(count).isEqualTo(1);
	}

	private boolean flywayVersionApplied(String version) {
		Integer count = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM flyway_schema_history WHERE version = ? AND success = 1",
				Integer.class,
				version);
		return count != null && count > 0;
	}
}