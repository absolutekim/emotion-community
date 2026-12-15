package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.dao.DiaryRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.entity.Diary;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.DiaryCreatedAtTestSupport;
import com.kimbo.emotion_community_api.support.DiaryLocalDates;
import com.kimbo.emotion_community_api.support.S3PresignTestSupport;

import jakarta.persistence.EntityManager;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * Korea {@code 2025-01-01 00:00:00} — first instant of the new KST day.
 */
@SpringBootTest
@Transactional
class TodayEmotionKoreaAt000000MysqlTest {

	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
	private static final Instant CLOCK_INSTANT = Instant.parse("2024-12-31T15:00:00Z");

	@TestConfiguration
	static class ClockAtKoreaMidnightConfig {

		@Bean
		@Primary
		Clock koreaMidnightClock() {
			return Clock.fixed(CLOCK_INSTANT, ZoneOffset.UTC);
		}
	}

	@Autowired
	private Clock clock;

	@Autowired
	private TodayEmotionPublicDisplayService todayEmotionPublicDisplayService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private DiaryRepository diaryRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private EntityManager entityManager;

	@MockitoBean
	private S3Presigner s3Presigner;

	@BeforeEach
	void stubS3() throws Exception {
		S3PresignTestSupport.stubListPublicPresign(s3Presigner);
	}

	@Test
	void excludesPreviousKoreaDayLastSecond() {
		assertThat(clock.instant()).isEqualTo(CLOCK_INSTANT);
		User author = publicAuthor("mysql_000000_prev_");
		var dec31 = java.time.LocalDate.of(2024, 12, 31);
		Instant lastSecondPrevDay = DiaryLocalDates.startOfNextDayExclusive(dec31, SEOUL).minusSeconds(1);

		Diary diary = diaryRepository.saveAndFlush(new Diary(author, "yesterday", "두려움"));
		DiaryCreatedAtTestSupport.stampAndVerify(diaryRepository, entityManager, jdbcTemplate, diary.getId(), lastSecondPrevDay);
		var jan1 = java.time.LocalDate.of(2025, 1, 1);
		var jan1Start = DiaryLocalDates.startOfDayInclusive(jan1, SEOUL);
		var jan1End = DiaryLocalDates.startOfNextDayExclusive(jan1, SEOUL);
		DiaryCreatedAtTestSupport.assertDiaryCountInCreatedAtRange(
				jdbcTemplate, author.getId(), jan1Start, jan1End, 0);

		assertThat(todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(Set.of(author.getId())))
				.containsEntry(author.getId(), "");
	}

	@Test
	void includesDiaryExactlyAtKoreaMidnight() {
		User author = publicAuthor("mysql_000000_mid_");
		var jan1 = java.time.LocalDate.of(2025, 1, 1);
		Instant koreaMidnight = DiaryLocalDates.startOfDayInclusive(jan1, SEOUL);

		Diary diary = diaryRepository.saveAndFlush(new Diary(author, "new-day", "희망"));
		DiaryCreatedAtTestSupport.stampAndVerify(diaryRepository, entityManager, jdbcTemplate, diary.getId(), koreaMidnight);

		assertThat(todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(Set.of(author.getId())))
				.containsEntry(author.getId(), "희망");
	}

	@Test
	void koreaMidnightEmptyDayWhenOnlyPreviousDiary() {
		User author = publicAuthor("mysql_000000_empty_");
		var dec31 = java.time.LocalDate.of(2024, 12, 31);
		Instant morningDec31 = DiaryLocalDates.startOfDayInclusive(dec31, SEOUL).plusSeconds(60);

		Diary diary = diaryRepository.saveAndFlush(new Diary(author, "old year", "슬픔"));
		DiaryCreatedAtTestSupport.stampAndVerify(diaryRepository, entityManager, jdbcTemplate, diary.getId(), morningDec31);

		assertThat(todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(Set.of(author.getId())))
				.containsEntry(author.getId(), "");
	}

	private User publicAuthor(String prefix) {
		User author = userRepository.save(new User(prefix + System.nanoTime(), passwordEncoder.encode("password12")));
		author.setTodayEmotionPublic(true);
		return userRepository.saveAndFlush(author);
	}
}