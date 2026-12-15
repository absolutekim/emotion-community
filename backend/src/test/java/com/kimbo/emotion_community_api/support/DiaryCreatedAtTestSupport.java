package com.kimbo.emotion_community_api.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import org.springframework.jdbc.core.JdbcTemplate;

import com.kimbo.emotion_community_api.dao.DiaryRepository;
import com.kimbo.emotion_community_api.entity.Diary;

import jakarta.persistence.EntityManager;

public final class DiaryCreatedAtTestSupport {

	private DiaryCreatedAtTestSupport() {
	}

	/**
	 * Sets {@code created_at} through JPA (same path as production reads) and verifies JDBC read-back.
	 */
	public static Instant stampAndVerify(
			DiaryRepository diaryRepository,
			EntityManager entityManager,
			JdbcTemplate jdbcTemplate,
			long diaryId,
			Instant createdAt) {
		Instant truncated = createdAt.truncatedTo(ChronoUnit.SECONDS);
		Diary diary = diaryRepository.findById(diaryId).orElseThrow();
		diary.setCreatedAt(truncated);
		diaryRepository.saveAndFlush(diary);
		entityManager.clear();

		assertThat(diaryRepository.findById(diaryId).orElseThrow().getCreatedAt()).isEqualTo(truncated);

		Instant readBack = jdbcTemplate.queryForObject(
				"SELECT created_at FROM diaries WHERE id = ?",
				(rs, rowNum) -> {
					LocalDateTime local = rs.getObject(1, LocalDateTime.class);
					return local.atZone(ZoneOffset.UTC).toInstant();
				},
				diaryId);
		assertThat(readBack)
				.as("MySQL read-back for diary id=%s", diaryId)
				.isEqualTo(truncated);
		return truncated;
	}

	public static void assertDiaryCountInCreatedAtRange(
			JdbcTemplate jdbcTemplate,
			long userId,
			Instant startInclusive,
			Instant endExclusive,
			int expectedCount) {
		Long count = jdbcTemplate.queryForObject(
				"""
						SELECT COUNT(*)
						FROM diaries
						WHERE user_id = ?
						AND created_at >= ?
						AND created_at < ?
						""",
				Long.class,
				userId,
				Timestamp.from(startInclusive.truncatedTo(ChronoUnit.SECONDS)),
				Timestamp.from(endExclusive.truncatedTo(ChronoUnit.SECONDS)));
		assertThat(count)
				.as("diaries in [%s, %s) for user %s", startInclusive, endExclusive, userId)
				.isEqualTo((long) expectedCount);
	}
}