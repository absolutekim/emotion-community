package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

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
import com.kimbo.emotion_community_api.dto.AnalyzeEmotionResponse;
import com.kimbo.emotion_community_api.dto.UpdateDiaryRequest;
import com.kimbo.emotion_community_api.entity.Diary;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.DiaryCreatedAtTestSupport;
import com.kimbo.emotion_community_api.support.DiaryLocalDates;
import com.kimbo.emotion_community_api.support.MutableTestClock;
import com.kimbo.emotion_community_api.support.S3PresignTestSupport;

import jakarta.persistence.EntityManager;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@SpringBootTest
@Transactional
class TodayEmotionRepresentativeDiaryLifecycleTest {

	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
	private static final Instant FIXED_NOON_KST = Instant.parse("2025-01-15T03:00:00Z");

	static final MutableTestClock MUTABLE_CLOCK = new MutableTestClock(FIXED_NOON_KST, ZoneOffset.UTC);

	@TestConfiguration
	static class MutableClockConfig {

		@Bean
		@Primary
		Clock fixedClock() {
			return MUTABLE_CLOCK;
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
	private EmotionInferenceService emotionInferenceService;

	@MockitoBean
	private S3Presigner s3Presigner;

	@BeforeEach
	void setUp() throws Exception {
		MUTABLE_CLOCK.setInstant(FIXED_NOON_KST);
		S3PresignTestSupport.stubListPublicPresign(s3Presigner);
		when(emotionInferenceService.analyze(anyString())).thenAnswer(invocation -> new AnalyzeEmotionResponse("분석감정"));
	}

	@Test
	void sameCreatedAtSecondPicksHigherId() {
		User author = publicAuthor("mysql_id_desc_");
		Instant sameSecond = dayInstant(2025, 1, 15, 10, 0, 0);

		Diary older = diaryRepository.saveAndFlush(new Diary(author, "a", "슬픔"));
		Diary newer = diaryRepository.saveAndFlush(new Diary(author, "b", "기쁨"));
		DiaryCreatedAtTestSupport.stampAndVerify(diaryRepository, entityManager, jdbcTemplate, older.getId(), sameSecond);
		DiaryCreatedAtTestSupport.stampAndVerify(diaryRepository, entityManager, jdbcTemplate, newer.getId(), sameSecond);

		assertThat(newer.getId()).isGreaterThan(older.getId());
		assertThat(todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(Set.of(author.getId())))
				.containsEntry(author.getId(), "기쁨");
	}

	@Test
	void updatingLatestDiaryChangesRepresentativeEmotion() {
		User author = publicAuthor("mysql_update_");
		Instant base = dayInstant(2025, 1, 15, 9, 0, 0);

		Diary first = diaryRepository.saveAndFlush(new Diary(author, "first", "슬픔"));
		Diary latest = diaryRepository.saveAndFlush(new Diary(author, "latest", "기쁨"));
		DiaryCreatedAtTestSupport.stampAndVerify(diaryRepository, entityManager, jdbcTemplate, first.getId(), base.plusSeconds(10));
		DiaryCreatedAtTestSupport.stampAndVerify(diaryRepository, entityManager, jdbcTemplate, latest.getId(), base.plusSeconds(20));

		when(emotionInferenceService.analyze("latest edited")).thenReturn(new AnalyzeEmotionResponse("설렘"));
		diaryService.update(author.getId(), latest.getId(), new UpdateDiaryRequest("latest edited"));
		diaryRepository.flush();
		entityManager.clear();

		assertThat(todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(Set.of(author.getId())))
				.containsEntry(author.getId(), "설렘");
	}

	@Test
	void deletingLatestFallsBackToNextNewest() {
		User author = publicAuthor("mysql_delete_");
		Instant base = dayInstant(2025, 1, 15, 8, 0, 0);

		Diary first = diaryRepository.saveAndFlush(new Diary(author, "keep", "슬픔"));
		Diary latest = diaryRepository.saveAndFlush(new Diary(author, "drop", "기쁨"));
		DiaryCreatedAtTestSupport.stampAndVerify(diaryRepository, entityManager, jdbcTemplate, first.getId(), base.plusSeconds(5));
		DiaryCreatedAtTestSupport.stampAndVerify(diaryRepository, entityManager, jdbcTemplate, latest.getId(), base.plusSeconds(50));

		diaryService.delete(author.getId(), latest.getId());
		diaryRepository.flush();
		entityManager.clear();

		assertThat(todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(Set.of(author.getId())))
				.containsEntry(author.getId(), "슬픔");
	}

	@Test
	void deletingLastDiaryShowsEmpty() {
		User author = publicAuthor("mysql_delete_last_");
		Instant base = dayInstant(2025, 1, 15, 7, 0, 0);

		Diary only = diaryRepository.saveAndFlush(new Diary(author, "only", "사랑"));
		DiaryCreatedAtTestSupport.stampAndVerify(diaryRepository, entityManager, jdbcTemplate, only.getId(), base);

		diaryService.delete(author.getId(), only.getId());
		diaryRepository.flush();
		entityManager.clear();

		assertThat(todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(Set.of(author.getId())))
				.containsEntry(author.getId(), "");
	}

	private static Instant dayInstant(int year, int month, int day, int hour, int minute, int second) {
		return java.time.LocalDate.of(year, month, day)
				.atTime(hour, minute, second)
				.atZone(SEOUL)
				.toInstant();
	}

	private User publicAuthor(String prefix) {
		User author = userRepository.save(new User(prefix + System.nanoTime(), passwordEncoder.encode("password12")));
		author.setTodayEmotionPublic(true);
		return userRepository.saveAndFlush(author);
	}
}