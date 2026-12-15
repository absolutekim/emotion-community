package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Set;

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
import com.kimbo.emotion_community_api.support.DiaryLocalDates;
import com.kimbo.emotion_community_api.support.S3PresignTestSupport;

import jakarta.persistence.EntityManager;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@SpringBootTest
@Transactional
class TodayEmotionKoreaBoundaryTest {

	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	@TestConfiguration
	static class ClockAtKoreaEoyBoundaryConfig {

		@Bean
		@Primary
		Clock koreaEoyClock() {
			return Clock.fixed(Instant.parse("2024-12-31T14:59:59Z"), ZoneOffset.UTC);
		}
	}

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

	@Test
	void lastSecondOfKoreaYearStillUsesThatDaysDiary() throws Exception {
		S3PresignTestSupport.stubListPublicPresign(s3Presigner);

		User author = userRepository.save(new User("k_boundary_eoy_" + System.nanoTime(), passwordEncoder.encode("password12")));
		author.setTodayEmotionPublic(true);
		userRepository.saveAndFlush(author);

		var dec31 = java.time.LocalDate.of(2024, 12, 31);
		var start = DiaryLocalDates.startOfDayInclusive(dec31, SEOUL);
		Diary diary = diaryRepository.save(new Diary(author, "eoy", "설렘"));
		stamp(diary.getId(), start.plusSeconds(30));
		entityManager.clear();

		assertThat(todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(Set.of(author.getId())))
				.containsEntry(author.getId(), "설렘");
	}

	private void stamp(long diaryId, Instant createdAt) {
		jdbcTemplate.update("UPDATE diaries SET created_at = ? WHERE id = ?", java.sql.Timestamp.from(createdAt), diaryId);
	}
}