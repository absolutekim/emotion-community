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
import com.kimbo.emotion_community_api.dto.CommunityPostSummaryResponse;
import com.kimbo.emotion_community_api.entity.CommunityPost;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.NicknamePolicy;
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
	void listItemsIncludeAuthorDisplayNameAndCreatedAt() {
		author.setNickname("목록별명");
		userRepository.saveAndFlush(author);
		CommunityPost saved = communityPostRepository.save(new CommunityPost(author, "목록 제목", "본문"));
		entityManager.flush();
		entityManager.clear();

		var page = communityPostService.listPublicByPageNumber(null, 1, PAGE_SIZE, null);
		var item = page.items().stream().filter(i -> i.id() == saved.getId()).findFirst().orElseThrow();

		assertThat(item.title()).isEqualTo("목록 제목");
		assertThat(item.authorDisplayName()).isEqualTo("목록별명");
		Instant persistedCreatedAt = communityPostRepository.findById(saved.getId()).orElseThrow().getCreatedAt();
		assertThat(item.createdAt()).isEqualTo(persistedCreatedAt);
	}

	@Test
	void listAuthorDisplayNameUsesFallbackWhenNicknameUnset() {
		CommunityPost saved = communityPostRepository.save(new CommunityPost(author, "fallback-title", "본문"));
		var page = communityPostService.listPublicByPageNumber(null, 1, PAGE_SIZE, null);
		var item = page.items().stream().filter(i -> i.id() == saved.getId()).findFirst().orElseThrow();
		assertThat(item.authorDisplayName()).isEqualTo(NicknamePolicy.PUBLIC_FALLBACK);
	}

	@Test
	void pagesStaySortedWithoutDuplicatesOrGaps() {
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < 25; i++) {
			CommunityPost saved = communityPostRepository.save(new CommunityPost(author, "title-" + i, "body-" + i));
			ids.add(saved.getId());
		}
		stampDescendingTimes(ids, Instant.parse("2037-06-01T00:00:00Z"));

		var first = communityPostService.listPublicByPageNumber(null, 1, PAGE_SIZE, null);
		assertThat(first.page()).isEqualTo(1);
		assertThat(first.items()).hasSize(PAGE_SIZE);
		assertThat(first.items().stream().map(CommunityPostSummaryResponse::id).toList())
				.containsExactlyElementsOf(ids.subList(0, PAGE_SIZE));

		HashSet<Long> seen = new HashSet<>();
		for (int pageNum = 1; pageNum <= 3; pageNum++) {
			var page = communityPostService.listPublicByPageNumber(null, pageNum, PAGE_SIZE, null);
			for (CommunityPostSummaryResponse item : page.items()) {
				if (!ids.contains(item.id())) {
					continue;
				}
				assertThat(seen.add(item.id()))
						.as("post %s appears only once across pages", item.id())
						.isTrue();
			}
		}
		assertThat(seen).containsExactlyInAnyOrderElementsOf(ids);
	}

	@Test
	void focusPostIdOpensSamePageAsDirectPageNavigation() {
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < 30; i++) {
			CommunityPost saved = communityPostRepository.save(new CommunityPost(author, "around-" + i, "body"));
			ids.add(saved.getId());
		}
		stampDescendingTimes(ids, Instant.parse("2037-05-01T00:00:00Z"));
		long anchorId = ids.get(25);

		int expectedPage = communityPostService.resolvePublicPageForPost(anchorId, PAGE_SIZE);
		var byFocus = communityPostService.listPublicByPageNumber(null, 1, PAGE_SIZE, anchorId);
		var byPage = communityPostService.listPublicByPageNumber(null, expectedPage, PAGE_SIZE, null);

		assertThat(byFocus.page()).isEqualTo(expectedPage);
		assertThat(byFocus.items().stream().map(CommunityPostSummaryResponse::id).toList())
				.containsExactlyElementsOf(byPage.items().stream().map(CommunityPostSummaryResponse::id).toList());
		assertThat(byFocus.items().stream().map(CommunityPostSummaryResponse::id).toList()).contains(anchorId);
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
		assertThat(page.items().stream().map(CommunityPostSummaryResponse::id).toList())
				.contains(tieA.getId(), tieB.getId());
		assertThat(page.items().stream().map(CommunityPostSummaryResponse::id).distinct().count())
				.isEqualTo(page.items().size());
	}

	@Test
	void firstAndLastPagesAreReachable() {
		List<Long> ids = new ArrayList<>();
		for (int i = 0; i < 22; i++) {
			CommunityPost saved = communityPostRepository.save(new CommunityPost(author, "stable-" + i, "body"));
			ids.add(saved.getId());
		}
		stampDescendingTimes(ids, Instant.parse("2037-01-01T00:00:00Z"));

		var first = communityPostService.listPublicByPageNumber(null, 1, PAGE_SIZE, null);
		int lastTestPage = communityPostService.resolvePublicPageForPost(ids.getLast(), PAGE_SIZE);
		var last = communityPostService.listPublicByPageNumber(null, lastTestPage, PAGE_SIZE, null);

		assertThat(first.page()).isEqualTo(1);
		assertThat(last.page()).isEqualTo(lastTestPage);
		assertThat(first.items()).hasSize(PAGE_SIZE);
		assertThat(last.items().stream().map(CommunityPostSummaryResponse::id).toList()).contains(ids.getLast());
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