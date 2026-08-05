package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.dao.DiaryRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.entity.Diary;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.DiaryLocalDates;

@SpringBootTest
@Transactional
class DiaryCalendarTest {

	private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

	@Autowired
	private DiaryService diaryService;

	@Autowired
	private DiaryRepository diaryRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private User userA;
	private User userB;

	@BeforeEach
	void setUp() {
		userA = userRepository.save(new User("diary_calendar_a", passwordEncoder.encode("password12")));
		userB = userRepository.save(new User("diary_calendar_b", passwordEncoder.encode("password12")));
	}

	@Test
	void sameLocalDayShowsTwoEmotionsForUserA() {
		Instant morning = localInstant(2026, 3, 15, 9, 0);
		Instant evening = localInstant(2026, 3, 15, 21, 30);
		saveDiary(userA, "happy day", "행복", morning);
		saveDiary(userA, "sad night", "슬픔", evening);

		var march = diaryService.listForUserInCalendarMonth(userA.getId(), 2026, 3, ZONE.getId());

		assertThat(march).hasSize(2);
		assertThat(march.stream().map(d -> d.emotion()).collect(Collectors.toSet()))
				.containsExactlyInAnyOrder("행복", "슬픔");
		assertThat(march.stream().map(d -> DiaryLocalDates.toLocalDate(d.createdAt(), ZONE)).distinct())
				.containsExactly(java.time.LocalDate.of(2026, 3, 15));
	}

	@Test
	void monthBoundaryPlacesDiariesInCorrectMonths() {
		Instant monthEnd = localInstant(2026, 1, 31, 23, 30);
		Instant nextMonthStart = localInstant(2026, 2, 1, 0, 30);
		long janId = saveDiary(userA, "jan end", "행복", monthEnd).getId();
		long febId = saveDiary(userA, "feb start", "슬픔", nextMonthStart).getId();

		var january = diaryService.listForUserInCalendarMonth(userA.getId(), 2026, 1, ZONE.getId());
		var february = diaryService.listForUserInCalendarMonth(userA.getId(), 2026, 2, ZONE.getId());

		assertThat(january).extracting(d -> d.id()).containsExactly(janId);
		assertThat(february).extracting(d -> d.id()).containsExactly(febId);
	}

	@Test
	void emptyMonthReturnsEmptyList() {
		saveDiary(userA, "april only", "행복", localInstant(2026, 4, 10, 12, 0));

		var may = diaryService.listForUserInCalendarMonth(userA.getId(), 2026, 5, ZONE.getId());

		assertThat(may).isEmpty();
	}

	@Test
	void acceptsWindowsKoreaStandardTimeZoneId() {
		saveDiary(userA, "tz", "행복", localInstant(2026, 7, 1, 12, 0));

		var july = diaryService.listForUserInCalendarMonth(userA.getId(), 2026, 7, "Korea Standard Time");

		assertThat(july).hasSize(1);
	}

	@Test
	void userBDoesNotSeeUserADiaries() {
		saveDiary(userA, "private", "행복", localInstant(2026, 6, 5, 10, 0));
		saveDiary(userB, "mine", "슬픔", localInstant(2026, 6, 5, 11, 0));

		var forB = diaryService.listForUserInCalendarMonth(userB.getId(), 2026, 6, ZONE.getId());

		assertThat(forB).hasSize(1);
		assertThat(forB.get(0).content()).isEqualTo("mine");
		assertThat(forB.get(0).emotion()).isEqualTo("슬픔");
	}

	private Diary saveDiary(User user, String content, String emotion, Instant createdAt) {
		Diary diary = diaryRepository.save(new Diary(user, content, emotion));
		ReflectionTestUtils.setField(diary, "createdAt", createdAt);
		return diaryRepository.save(diary);
	}

	private static Instant localInstant(int year, int month, int day, int hour, int minute) {
		return LocalDateTime.of(year, month, day, hour, minute).atZone(ZONE).toInstant();
	}
}