package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;

import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.CommunityPostResponse;
import com.kimbo.emotion_community_api.entity.CommunityPost;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.S3PresignTestSupport;

import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@SpringBootTest
@Transactional
class CommunityPostListPageNumberTest {

	private static final int PAGE_SIZE = 20;

	@Autowired
	private CommunityPostService communityPostService;

	@Autowired
	private CommunityPostRepository communityPostRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private EntityManager entityManager;

	@MockitoBean
	private S3Presigner s3Presigner;

	private User author;

	@BeforeEach
	void stubS3() throws Exception {
		S3PresignTestSupport.stubListPublicPresign(s3Presigner);
	}

	@BeforeEach
	void setUp() {
		author = userRepository.save(new User("post_page_" + System.nanoTime(), passwordEncoder.encode("password12")));
	}

	@Test
	void pagesStaySortedWithoutDuplicatesOrGaps() {
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < 25; i++) {
			CommunityPost saved = communityPostRepository.save(new CommunityPost(author, "title-" + i, "body-" + i));
			ids.add(saved.getId());
		}
		stampDescendingTimes(ids, Instant.parse("2030-06-01T00:00:00Z"));

		var first = communityPostService.listPublicByPageNumber(null, 1, PAGE_SIZE, null);
		assertThat(first.page()).isEqualTo(1);
		assertThat(first.items()).hasSize(20);
		assertThat(first.hasMore()).isTrue();
		assertThat(first.totalPages()).isEqualTo(2);

		var second = communityPostService.listPublicByPageNumber(null, 2, PAGE_SIZE, null);
		var pageTestIds = new ArrayList<Long>();
		first.items().forEach(item -> pageTestIds.add(item.id()));
		second.items().forEach(item -> pageTestIds.add(item.id()));

		assertThat(pageTestIds.stream().filter(ids::contains).distinct().toList()).hasSize(25);
		assertThat(new HashSet<>(pageTestIds)).hasSize(pageTestIds.size());
		assertThat(pageTestIds).containsExactlyElementsOf(ids);
	}

	@Test
	void focusPostIdOpensSamePageAsDirectPageNavigation() {
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < 30; i++) {
			CommunityPost saved = communityPostRepository.save(new CommunityPost(author, "around-" + i, "body"));
			ids.add(saved.getId());
		}
		stampDescendingTimes(ids, Instant.parse("2029-05-01T00:00:00Z"));
		long anchorId = ids.get(25);

		int expectedPage = communityPostService.resolvePublicPageForPost(anchorId, PAGE_SIZE);
		var byFocus = communityPostService.listPublicByPageNumber(null, 1, PAGE_SIZE, anchorId);
		var byPage = communityPostService.listPublicByPageNumber(null, expectedPage, PAGE_SIZE, null);

		assertThat(byFocus.page()).isEqualTo(expectedPage);
		assertThat(byFocus.items().stream().map(CommunityPostResponse::id).toList())
				.containsExactlyElementsOf(byPage.items().stream().map(CommunityPostResponse::id).toList());
		assertThat(byFocus.items().stream().map(CommunityPostResponse::id).toList()).contains(anchorId);
	}

	@Test
	void sameCreatedAtUsesStablePageOrder() {
		CommunityPost tieA = communityPostRepository.save(new CommunityPost(author, "TIE_A", "body"));
		CommunityPost tieB = communityPostRepository.save(new CommunityPost(author, "TIE_B", "body"));
		Instant tieInstant = Instant.parse("2030-06-15T12:00:00Z");
		jdbcTemplate.update(
				"UPDATE community_posts SET created_at = ? WHERE id = ?",
				Timestamp.from(tieInstant),
				tieA.getId());
		jdbcTemplate.update(
				"UPDATE community_posts SET created_at = ? WHERE id = ?",
				Timestamp.from(tieInstant),
				tieB.getId());
		entityManager.clear();

		int pageForB = communityPostService.resolvePublicPageForPost(tieB.getId(), PAGE_SIZE);
		var page = communityPostService.listPublicByPageNumber(null, pageForB, PAGE_SIZE, null);
		assertThat(page.items().stream().map(CommunityPostResponse::id).toList())
				.contains(tieA.getId(), tieB.getId());
		assertThat(page.items().stream().map(CommunityPostResponse::id).distinct().count())
				.isEqualTo(page.items().size());
	}

	@Test
	void firstAndLastPagesAreReachable() {
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < 22; i++) {
			CommunityPost saved = communityPostRepository.save(new CommunityPost(author, "stable-" + i, "body"));
			ids.add(saved.getId());
		}
		stampDescendingTimes(ids, Instant.parse("2030-01-01T00:00:00Z"));

		var first = communityPostService.listPublicByPageNumber(null, 1, PAGE_SIZE, null);
		var last = communityPostService.listPublicByPageNumber(null, first.totalPages(), PAGE_SIZE, null);

		assertThat(first.page()).isEqualTo(1);
		assertThat(last.page()).isEqualTo(2);
		assertThat(first.items()).hasSize(20);
		assertThat(last.items()).hasSize(2);
		assertThat(new HashSet<>(first.items().stream().map(CommunityPostResponse::id).toList()))
				.doesNotContainAnyElementsOf(last.items().stream().map(CommunityPostResponse::id).toList());
	}

	private void stampDescendingTimes(List<Long> ids, Instant newest) {
		communityPostRepository.flush();
		for (int i = 0; i < ids.size(); i++) {
			int updated = jdbcTemplate.update(
					"UPDATE community_posts SET created_at = ? WHERE id = ?",
					Timestamp.from(newest.minusSeconds(i)),
					ids.get(i));
			assertThat(updated).isEqualTo(1);
		}
		entityManager.clear();
	}
}