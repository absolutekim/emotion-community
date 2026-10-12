package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.kimbo.emotion_community_api.dao.CommunityPostRecommendRepository;
import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.entity.CommunityPost;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.S3PresignTestSupport;

import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@SpringBootTest
@Transactional
class CommunityPostRecommendTest {

	@Autowired
	private CommunityPostRecommendService communityPostRecommendService;

	@Autowired
	private CommunityPostService communityPostService;

	@Autowired
	private CommunityPostRecommendRepository communityPostRecommendRepository;

	@Autowired
	private CommunityPostRepository communityPostRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private S3Presigner s3Presigner;

	@Autowired
	private TransactionTemplate transactionTemplate;

	private User userA;
	private User userB;
	private long postId;

	@BeforeEach
	void setUp() throws Exception {
		S3PresignTestSupport.stubListPublicPresign(s3Presigner);
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		userA = userRepository.save(new User("recommend_flow_a_" + suffix, passwordEncoder.encode("password12")));
		userB = userRepository.save(new User("recommend_flow_b_" + suffix, passwordEncoder.encode("password12")));
		CommunityPost post = communityPostRepository.save(
				new CommunityPost(userA, "RECOMMEND_VERIFY_ZERO", "BODY"));
		postId = post.getId();
	}

	@Test
	void recommendFlowBetweenTwoUsers() {
		communityPostRecommendService.recommend(userA.getId(), postId);

		var asB = findListed(userB.getId());
		assertThat(asB.recommendCount()).isEqualTo(1);
		assertThat(asB.recommendedByMe()).isFalse();

		communityPostRecommendService.recommend(userB.getId(), postId);

		communityPostRecommendService.cancelRecommend(userA.getId(), postId);

		var finalA = findListed(userA.getId());
		var finalB = findListed(userB.getId());
		assertThat(finalA.recommendCount()).isEqualTo(1);
		assertThat(finalB.recommendCount()).isEqualTo(1);
		assertThat(finalA.recommendedByMe()).isFalse();
		assertThat(finalB.recommendedByMe()).isTrue();
	}

	@Test
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	void concurrentRecommendFromSameUserLeavesSingleRow() throws Exception {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		long[] committed = transactionTemplate.execute(status -> {
			User user = userRepository.save(new User("recommend_concurrent_a_" + suffix, passwordEncoder.encode("password12")));
			CommunityPost post = communityPostRepository.save(
					new CommunityPost(user, "RECOMMEND_CONCURRENT", "BODY"));
			return new long[] { user.getId(), post.getId() };
		});
		long concurrentUserId = committed[0];
		long concurrentPostId = committed[1];

		int threadCount = 8;
		ExecutorService pool = Executors.newFixedThreadPool(threadCount);
		CountDownLatch ready = new CountDownLatch(threadCount);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<?>> futures = new ArrayList<>();

		for (int i = 0; i < threadCount; i++) {
			futures.add(pool.submit(() -> {
				ready.countDown();
				try {
					start.await();
					communityPostRecommendService.recommend(concurrentUserId, concurrentPostId);
					return null;
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					throw new RuntimeException(e);
				}
			}));
		}

		ready.await();
		start.countDown();
		for (Future<?> future : futures) {
			future.get();
		}
		pool.shutdown();

		long rowCount = communityPostRecommendRepository.findAll().stream()
				.filter(r -> r.getPost().getId().equals(concurrentPostId) && r.getUser().getId().equals(concurrentUserId))
				.count();
		assertThat(rowCount).isEqualTo(1);
		assertThat(communityPostService.listPublicByPageNumber(concurrentUserId, 1, 20, concurrentPostId).items().stream()
				.filter(p -> p.id() == concurrentPostId)
				.findFirst()
				.orElseThrow()
				.recommendCount()).isEqualTo(1);
	}

	@Test
	void repeatRecommendAndCancelAreIdempotent() {
		communityPostRecommendService.recommend(userA.getId(), postId);
		communityPostRecommendService.recommend(userA.getId(), postId);
		assertThat(findListed(userA.getId()).recommendCount()).isEqualTo(1);
		assertThat(findListed(userA.getId()).recommendedByMe()).isTrue();

		communityPostRecommendService.cancelRecommend(userA.getId(), postId);
		communityPostRecommendService.cancelRecommend(userA.getId(), postId);
		assertThat(findListed(userA.getId()).recommendCount()).isZero();
		assertThat(findListed(userA.getId()).recommendedByMe()).isFalse();
	}

	private com.kimbo.emotion_community_api.dto.CommunityPostResponse findListed(long viewerUserId) {
		return communityPostService.listPublicByPageNumber(viewerUserId, 1, 20, postId).items().stream()
				.filter(p -> p.id() == postId)
				.findFirst()
				.orElseThrow();
	}
}