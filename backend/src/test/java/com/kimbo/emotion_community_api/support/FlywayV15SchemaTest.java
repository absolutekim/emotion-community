package com.kimbo.emotion_community_api.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = { "spring.session.store-type=none" })
class FlywayV15SchemaTest {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void v15ColumnsPresent() {
		assertColumnExists("s3_pending_object_deletes", "next_attempt_at");
		assertColumnExists("community_post_image_uploads", "upload_expires_at");
		assertColumnExists("community_post_image_uploads", "object_purge_after");
		assertColumnExists("user_profile_avatar_uploads", "upload_expires_at");
		assertColumnExists("user_profile_background_uploads", "object_purge_after");
		assertThat(flywayVersionApplied("15")).isTrue();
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

	private boolean flywayVersionApplied(String version) {
		Integer count = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM flyway_schema_history WHERE version = ? AND success = 1",
				Integer.class,
				version);
		return count != null && count > 0;
	}
}