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
import com.kimbo.emotion_community_api.dto.SelfTodayEmotionResponse;
import com.kimbo.emotion_community_api.entity.Diary;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.DiaryLocalDates;
import com.kimbo.emotion_community_api.support.S3PresignTestSupport;

import jakarta.persistence.EntityManager;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@SpringBootTest
@Transactional
class TodayEmotionKoreaMidnightRolloverTest {

	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
	private static final Instant KOREA_MIDNIGHT_NYE = Instant.parse("2024-12-31T15:00:00Z");

	@TestConfiguration
	static class ClockAtKoreaMidnightNyeConfig {

		@Bean
		@Primary
		Clock koreaMidnightNyeClock() {
			return Clock.fixed(KOREA_MIDNIGHT_NYE, ZoneOffset.UTC);
		}
	}

	@Autowired
	private TodayEmotionPublicDisplayService todayEmotionPublicDisplayService;

	@Autowired
	private DiaryService diaryService;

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
	void koreaMidnightStartsEmptyDayUntilNewDiary() {
		User author = userRepository.save(new User("k_rollover_empty_" + System.nanoTime(), passwordEncoder.encode("password12")));
		author.setTodayEmotionPublic(true);
		userRepository.saveAndFlush(author);

		var dec31 = java.time.LocalDate.of(2024, 12, 31);
		var startDec31 = DiaryLocalDates.startOfDayInclusive(dec31, SEOUL);
		Diary oldDay = diaryRepository.save(new Diary(author, "old year", "슬픔"));
		stamp(oldDay.getId(), startDec31.plusSeconds(30));
		entityManager.clear();

		assertThat(todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(Set.of(author.getId())))
				.containsEntry(author.getId(), "");
	}

	@Test
	void selfTodayEmotionEndpointMatchesDisplayService() {
		User author = userRepository.save(new User("k_self_api_" + System.nanoTime(), passwordEncoder.encode("password12")));
		author.setTodayEmotionPublic(true);
		userRepository.saveAndFlush(author);

		var jan1 = java.time.LocalDate.of(2025, 1, 1);
		var startJan1 = DiaryLocalDates.startOfDayInclusive(jan1, SEOUL);
		Diary today = diaryRepository.save(new Diary(author, "new year", "기쁨"));
		stamp(today.getId(), startJan1.plusSeconds(5));
		entityManager.clear();

		SelfTodayEmotionResponse response = diaryService.getSelfTodayEmotion(author.getId());
		assertThat(response.todayEmotionPublic()).isTrue();
		assertThat(response.authorTodayEmotion()).isEqualTo("기쁨");
	}

	@Test
	void privateUserSelfTodayEmotionOmitsLabel() {
		User author = userRepository.save(new User("k_self_private_" + System.nanoTime(), passwordEncoder.encode("password12")));
		author.setTodayEmotionPublic(false);
		userRepository.saveAndFlush(author);
		diaryRepository.save(new Diary(author, "secret", "사랑"));
		entityManager.clear();

		SelfTodayEmotionResponse response = diaryService.getSelfTodayEmotion(author.getId());
		assertThat(response.todayEmotionPublic()).isFalse();
		assertThat(response.authorTodayEmotion()).isNull();
	}

	private void stamp(long diaryId, Instant createdAt) {
		jdbcTemplate.update("UPDATE diaries SET created_at = ? WHERE id = ?", java.sql.Timestamp.from(createdAt), diaryId);
	}
}