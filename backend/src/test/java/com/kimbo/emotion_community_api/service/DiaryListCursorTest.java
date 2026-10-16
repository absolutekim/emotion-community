package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.dao.DiaryRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.DiaryResponse;
import com.kimbo.emotion_community_api.entity.Diary;
import com.kimbo.emotion_community_api.entity.User;

@SpringBootTest
@Transactional
class DiaryListCursorTest {

	@Autowired
	private DiaryService diaryService;

	@Autowired
	private DiaryRepository diaryRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private User userA;
	private User userB;

	@BeforeEach
	void setUp() {
		userA = userRepository.save(new User("diary_cursor_a", passwordEncoder.encode("password12")));
		userB = userRepository.save(new User("diary_cursor_b", passwordEncoder.encode("password12")));
	}

	@Test
	void pagesStaySortedWithoutDuplicatesOrGaps() {
		for (int i = 0; i < 25; i++) {
			diaryRepository.save(new Diary(userA, "entry-" + i, "행복"));
		}

		var first = diaryService.listPageForUser(userA.getId(), 20, null, null);
		assertThat(first.items()).hasSize(20);
		assertThat(first.hasMore()).isTrue();

		DiaryResponse lastOnFirst = first.items().get(19);
		var second = diaryService.listPageForUser(
				userA.getId(),
				20,
				lastOnFirst.createdAt(),
				lastOnFirst.id());
		assertThat(second.items()).hasSize(5);
		assertThat(second.hasMore()).isFalse();

		List<Long> pagedIds = new ArrayList<>();
		first.items().forEach(item -> pagedIds.add(item.id()));
		second.items().forEach(item -> pagedIds.add(item.id()));
		assertThat(pagedIds).hasSize(25);
		assertThat(new HashSet<>(pagedIds)).hasSize(25);

		var full = diaryService.listForUser(userA.getId()).stream().map(DiaryResponse::id).toList();
		assertThat(pagedIds).containsExactlyElementsOf(full);
	}

	@Test
	void sameCreatedAtUsesIdCursorWithoutDuplicateOrSkip() {
		for (int i = 0; i < 19; i++) {
			diaryRepository.save(new Diary(userA, "pad-" + i, "행복"));
		}
		Diary tieA = diaryRepository.save(new Diary(userA, "TIE_A", "슬픔"));
		Diary tieB = diaryRepository.save(new Diary(userA, "TIE_B", "슬픔"));
		String tieAt = "2020-06-15 12:00:00";
		jdbcTemplate.update("UPDATE diaries SET created_at = ? WHERE id IN (?, ?)", tieAt, tieA.getId(), tieB.getId());

		var page1 = diaryService.listPageForUser(userA.getId(), 20, null, null);
		assertThat(page1.hasMore()).isTrue();
		DiaryResponse last = page1.items().get(19);
		var page2 = diaryService.listPageForUser(userA.getId(), 20, last.createdAt(), last.id());

		var allPaged = new ArrayList<>(page1.items());
		allPaged.addAll(page2.items());
		assertThat(allPaged.stream().map(DiaryResponse::id).distinct().count()).isEqualTo(allPaged.size());

		var fullContents = diaryService.listForUser(userA.getId()).stream().map(DiaryResponse::content).toList();
		assertThat(fullContents).contains("TIE_A", "TIE_B");
	}

	@Test
	void userBDoesNotReceiveUserADiaries() {
		for (int i = 0; i < 5; i++) {
			diaryRepository.save(new Diary(userA, "A-" + i, "행복"));
		}
		diaryRepository.save(new Diary(userB, "B-only", "슬픔"));

		var forA = collectAllPages(userA.getId());
		var forB = collectAllPages(userB.getId());

		assertThat(forA).hasSize(5);
		assertThat(forB).hasSize(1);
		assertThat(forB.get(0).content()).isEqualTo("B-only");
		forA.forEach(item -> assertThat(item.content()).startsWith("A-"));
	}

	private List<DiaryResponse> collectAllPages(long userId) {
		List<DiaryResponse> acc = new ArrayList<>();
		var cursorAt = (java.time.Instant) null;
		Long cursorId = null;
		for (int step = 0; step < 10; step++) {
			var page = diaryService.listPageForUser(userId, 20, cursorAt, cursorId);
			acc.addAll(page.items());
			if (!page.hasMore() || page.items().isEmpty()) {
				break;
			}
			DiaryResponse last = page.items().get(page.items().size() - 1);
			cursorAt = last.createdAt();
			cursorId = last.id();
		}
		return acc;
	}
}