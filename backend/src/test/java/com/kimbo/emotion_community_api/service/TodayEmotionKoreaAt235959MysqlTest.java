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
import org.springframework.test.annotation.Rollback;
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
 * Korea {@code 2024-12-31 23:59:59} — clock frozen one second before KST year end.
 */
@SpringBootTest
@Transactional
@Rollback
class TodayEmotionKoreaAt235959MysqlTest {

	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
	private static final Instant CLOCK_INSTANT = Instant.parse("2024-12-31T14:59:59Z");

	@TestConfiguration
	static class ClockAtKorea235959Config {

		@Bean
		@Primary
		Clock korea235959Clock() {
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
	void includesDiaryAtLastSecondOfKoreaDay() {
		assertThat(clock.instant()).isEqualTo(CLOCK_INSTANT);
		User author = publicAuthor("mysql_235959_in_");
		var dec31 = java.time.LocalDate.of(2024, 12, 31);
		var endExclusive = DiaryLocalDates.startOfNextDayExclusive(dec31, SEOUL);
		Instant lastSecond = endExclusive.minusSeconds(1);

		Diary diary = diaryRepository.saveAndFlush(new Diary(author, "last-sec", "설렘"));
		DiaryCreatedAtTestSupport.stampAndVerify(diaryRepository, entityManager, jdbcTemplate, diary.getId(), lastSecond);
		var dec31Start = DiaryLocalDates.startOfDayInclusive(dec31, SEOUL);
		DiaryCreatedAtTestSupport.assertDiaryCountInCreatedAtRange(
				jdbcTemplate, author.getId(), dec31Start, endExclusive, 1);
		assertThat(todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(Set.of(author.getId())))
				.containsEntry(author.getId(), "설렘");
	}

	@Test
	void excludesDiaryAtKoreaMidnightInstant() {
		User author = publicAuthor("mysql_235959_out_");
		var dec31 = java.time.LocalDate.of(2024, 12, 31);
		Instant koreaMidnight = DiaryLocalDates.startOfNextDayExclusive(dec31, SEOUL);

		Diary diary = diaryRepository.saveAndFlush(new Diary(author, "midnight", "기쁨"));
		DiaryCreatedAtTestSupport.stampAndVerify(diaryRepository, entityManager, jdbcTemplate, diary.getId(), koreaMidnight);

		assertThat(todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(Set.of(author.getId())))
				.containsEntry(author.getId(), "");
	}

	private User publicAuthor(String prefix) {
		User author = userRepository.save(new User(prefix + System.nanoTime(), passwordEncoder.encode("password12")));
		author.setTodayEmotionPublic(true);
		return userRepository.saveAndFlush(author);
	}
}