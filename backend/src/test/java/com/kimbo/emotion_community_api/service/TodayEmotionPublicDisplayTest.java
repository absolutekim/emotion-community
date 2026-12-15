package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.DiaryRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.CommunityPostCommentResponse;
import com.kimbo.emotion_community_api.dto.CommunityPostSummaryResponse;
import com.kimbo.emotion_community_api.entity.CommunityPost;
import com.kimbo.emotion_community_api.entity.Diary;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.DiaryCreatedAtTestSupport;
import com.kimbo.emotion_community_api.support.DiaryLocalDates;
import com.kimbo.emotion_community_api.support.S3PresignTestSupport;

import jakarta.persistence.EntityManager;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@SpringBootTest
@Transactional
class TodayEmotionPublicDisplayTest {

	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	@Autowired
	private TodayEmotionPublicDisplayService todayEmotionPublicDisplayService;

	@Autowired
	private CommunityPostService communityPostService;

	@Autowired
	private CommunityPostCommentService communityPostCommentService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private DiaryRepository diaryRepository;

	@Autowired
	private CommunityPostRepository communityPostRepository;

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
	void privateUserOmitsTodayEmotionFromCommunityList() {
		User author = userRepository.save(new User("emotion_private_" + System.nanoTime(), passwordEncoder.encode("password12")));
		author.setTodayEmotionPublic(false);
		userRepository.saveAndFlush(author);
		CommunityPost post = communityPostRepository.save(new CommunityPost(author, "t", "b"));

		var page = communityPostService.listPublicByPageNumber(null, 1, 20, null);
		CommunityPostSummaryResponse item = page.items().stream().filter(i -> i.id() == post.getId()).findFirst().orElseThrow();
		assertThat(item.authorTodayEmotion()).isNull();
	}

	@Test
	void publicUserWithoutDiaryTodayShowsEmptyEmotionOnList() {
		User author = userRepository.save(new User("emotion_empty_" + System.nanoTime(), passwordEncoder.encode("password12")));
		author.setTodayEmotionPublic(true);
		userRepository.saveAndFlush(author);
		CommunityPost post = communityPostRepository.save(new CommunityPost(author, "t", "b"));

		var page = communityPostService.listPublicByPageNumber(null, 1, 20, null);
		CommunityPostSummaryResponse item = page.items().stream().filter(i -> i.id() == post.getId()).findFirst().orElseThrow();
		assertThat(item.authorTodayEmotion()).isEmpty();
	}

	@Test
	void publicUserUsesLatestDiaryTodayByKoreaDate() {
		User author = userRepository.save(new User("emotion_multi_" + System.nanoTime(), passwordEncoder.encode("password12")));
		author.setTodayEmotionPublic(true);
		userRepository.saveAndFlush(author);

		var today = java.time.LocalDate.now(SEOUL);
		var start = DiaryLocalDates.startOfDayInclusive(today, SEOUL);
		Diary older = diaryRepository.save(new Diary(author, "old", "슬픔"));
		Diary newer = diaryRepository.save(new Diary(author, "new", "기쁨"));
		DiaryCreatedAtTestSupport.stampAndVerify(
				diaryRepository, entityManager, jdbcTemplate, older.getId(), start.plusSeconds(10));
		DiaryCreatedAtTestSupport.stampAndVerify(
				diaryRepository, entityManager, jdbcTemplate, newer.getId(), start.plusSeconds(100));

		Map<Long, String> batch = todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(Set.of(author.getId()));
		assertThat(batch.get(author.getId())).isEqualTo("기쁨");
	}

	@Test
	void userBDoesNotSeeUserAPrivateEmotionInComments() {
		User a = userRepository.save(new User("emotion_a_" + System.nanoTime(), passwordEncoder.encode("password12")));
		User b = userRepository.save(new User("emotion_b_" + System.nanoTime(), passwordEncoder.encode("password12")));
		a.setTodayEmotionPublic(false);
		b.setTodayEmotionPublic(true);
		userRepository.saveAllAndFlush(List.of(a, b));
		diaryRepository.save(new Diary(b, "body", "사랑"));
		CommunityPost post = communityPostRepository.save(new CommunityPost(a, "post", "body"));

		var aComment = communityPostCommentService.create(
				a.getId(), post.getId(), new com.kimbo.emotion_community_api.dto.CreateCommunityPostCommentRequest("c1", null));
		var bComment = communityPostCommentService.create(
				b.getId(), post.getId(), new com.kimbo.emotion_community_api.dto.CreateCommunityPostCommentRequest("c2", null));

		assertThat(aComment.authorTodayEmotion()).isNull();
		assertThat(bComment.authorTodayEmotion()).isEqualTo("사랑");
	}

}