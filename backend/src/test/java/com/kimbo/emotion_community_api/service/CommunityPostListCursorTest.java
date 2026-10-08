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
class CommunityPostListCursorTest {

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
		author = userRepository.save(new User("post_cursor_" + System.nanoTime(), passwordEncoder.encode("password12")));
	}

	@Test
	void pagesStaySortedWithoutDuplicatesOrGaps() {
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < 25; i++) {
			CommunityPost saved = communityPostRepository.save(new CommunityPost(author, "title-" + i, "body-" + i));
			ids.add(saved.getId());
		}
		stampDescendingTimes(ids, Instant.parse("2030-06-01T00:00:00Z"));

		var first = communityPostService.listPublicAround(null, ids.getFirst(), 20);
		assertThat(first.items()).hasSize(20);
		assertThat(first.hasMore()).isTrue();

		CommunityPostResponse lastOnFirst = first.items().get(19);
		var second = communityPostService.listPublicPage(
				null, 20, lastOnFirst.createdAt(), lastOnFirst.id());
		var pageTestIds = new ArrayList<Long>();
		first.items().forEach(item -> pageTestIds.add(item.id()));
		second.items().forEach(item -> pageTestIds.add(item.id()));
		var titledSecond = second.items().stream().filter(p -> p.title().startsWith("title-")).toList();
		assertThat(titledSecond).hasSize(5);

		assertThat(pageTestIds.stream().filter(ids::contains).distinct().toList()).hasSize(25);
		assertThat(new HashSet<>(pageTestIds)).hasSize(pageTestIds.size());
		var matched = pageTestIds.stream().filter(ids::contains).toList();
		assertThat(new HashSet<>(matched)).hasSize(25);
		assertThat(matched).containsExactlyElementsOf(ids);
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

	private List<CommunityPostResponse> collectAllPages(Long viewerUserId) {
		List<CommunityPostResponse> acc = new ArrayList<>();
		java.time.Instant cursorAt = null;
		Long cursorId = null;
		for (int step = 0; step < 20; step++) {
			var page = communityPostService.listPublicPage(viewerUserId, 20, cursorAt, cursorId);
			acc.addAll(page.items());
			if (!page.hasMore() || page.items().isEmpty()) {
				break;
			}
			CommunityPostResponse last = page.items().get(page.items().size() - 1);
			cursorAt = last.createdAt();
			cursorId = last.id();
		}
		return acc;
	}

	@Test
	void sameCreatedAtUsesIdCursorWithoutDuplicateOrSkip() {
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

		var page = communityPostService.listPublicAround(null, tieB.getId(), 20);
		assertThat(page.items().stream().map(CommunityPostResponse::id).toList())
				.contains(tieA.getId(), tieB.getId());
		assertThat(page.items().stream().map(CommunityPostResponse::id).distinct().count())
				.isEqualTo(page.items().size());

		CommunityPostResponse last = page.items().get(page.items().size() - 1);
		var next = communityPostService.listPublicPage(null, 20, last.createdAt(), last.id());
		long tieIdsInNext = next.items().stream()
				.map(CommunityPostResponse::id)
				.filter(id -> id.equals(tieA.getId()) || id.equals(tieB.getId()))
				.count();
		assertThat(tieIdsInNext).isZero();
	}

	@Test
	void newPostWhilePagingDoesNotShiftCompletedPages() {
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < 22; i++) {
			CommunityPost saved = communityPostRepository.save(new CommunityPost(author, "stable-" + i, "body"));
			ids.add(saved.getId());
		}
		stampDescendingTimes(ids, Instant.parse("2030-01-01T00:00:00Z"));
		var page1 = communityPostService.listPublicAround(null, ids.getFirst(), 20);
		List<Long> page1Ids = page1.items().stream().map(CommunityPostResponse::id).toList();

		CommunityPost inserted = communityPostRepository.save(new CommunityPost(author, "NEW_WHILE_PAGING", "body"));
		jdbcTemplate.update(
				"UPDATE community_posts SET created_at = ? WHERE id = ?",
				Timestamp.from(Instant.parse("2030-12-01T00:00:00Z")),
				inserted.getId());

		var page1Again = communityPostService.listPublicPage(null, 20, null, null);
		assertThat(page1Again.items().stream().map(CommunityPostResponse::id).toList()).isNotEqualTo(page1Ids);

		CommunityPostResponse lastOnFirst = page1.items().get(19);
		var page2 = communityPostService.listPublicPage(null, 20, lastOnFirst.createdAt(), lastOnFirst.id());
		assertThat(page2.items()).isNotEmpty();
		assertThat(new HashSet<>(page1Ids)).doesNotContainAnyElementsOf(
				page2.items().stream().map(CommunityPostResponse::id).toList());
	}

	@Test
	void aroundPostOpensAnchorWithoutEarlierPages() {
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < 30; i++) {
			CommunityPost saved = communityPostRepository.save(new CommunityPost(author, "around-" + i, "body"));
			ids.add(saved.getId());
		}
		stampDescendingTimes(ids, Instant.parse("2029-05-01T00:00:00Z"));
		long anchorId = ids.get(25);

		var around = communityPostService.listPublicAround(null, anchorId, 20);
		assertThat(around.items().stream().map(CommunityPostResponse::id).toList()).contains(anchorId);
		assertThat(around.items()).hasSizeLessThanOrEqualTo(20);
		assertThat(around.items().getFirst().id()).isNotEqualTo(anchorId);
		assertThat(around.hasMoreNewer()).isTrue();
		assertThat(around.hasMore()).isTrue();

		CommunityPostResponse newestVisible = around.items().getFirst();
		var newerPage = communityPostService.listPublicPageNewer(
				null, 20, newestVisible.createdAt(), newestVisible.id());
		assertThat(newerPage.items()).isNotEmpty();
		assertThat(newerPage.hasMoreNewer()).isNotNull();
	}

	@Test
	void aroundPostAnchorAtGlobalEndHasNoNewerSide() {
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			CommunityPost saved = communityPostRepository.save(new CommunityPost(author, "end-" + i, "body"));
			ids.add(saved.getId());
		}
		stampDescendingTimes(ids, Instant.parse("2028-01-01T00:00:00Z"));
		long newestId = ids.getFirst();

		var around = communityPostService.listPublicAround(null, newestId, 20);
		assertThat(around.items().getFirst().id()).isEqualTo(newestId);
		assertThat(around.hasMoreNewer()).isFalse();
	}
}