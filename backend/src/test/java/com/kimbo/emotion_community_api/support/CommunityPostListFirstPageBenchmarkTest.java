package com.kimbo.emotion_community_api.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.entity.CommunityPost;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.service.CommunityPostService;

import jakarta.persistence.EntityManagerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;

import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@SpringBootTest
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CommunityPostListFirstPageBenchmarkTest {

	static final int TARGET_POST_COUNT = 1000;
	static final String PERF_LOGIN = "community_list_perf_bench";

	@Autowired
	CommunityPostService communityPostService;

	@Autowired
	EntityManagerFactory entityManagerFactory;

	@Autowired
	UserRepository userRepository;

	@Autowired
	CommunityPostRepository communityPostRepository;

	@Autowired
	PasswordEncoder passwordEncoder;

	@MockitoBean
	S3Presigner s3Presigner;

	User author;
	long viewerUserId;

	@BeforeAll
	void seedOnce() throws Exception {
		S3PresignTestSupport.stubListPublicPresign(s3Presigner);
		author = userRepository.findByLoginId(PERF_LOGIN).orElseGet(() -> userRepository
				.save(new User(PERF_LOGIN, passwordEncoder.encode("password12"))));
		viewerUserId = author.getId();

		long existing = communityPostRepository.countByAuthor_Id(author.getId());
		if (existing >= TARGET_POST_COUNT) {
			return;
		}

		Instant base = Instant.parse("2020-01-01T00:00:00Z");
		List<CommunityPost> batch = new ArrayList<>(200);
		for (int i = 0; i < TARGET_POST_COUNT; i++) {
			CommunityPost post = new CommunityPost(author, "LIST_PERF_" + i, "perf");
			batch.add(post);
			if (batch.size() >= 200) {
				communityPostRepository.saveAll(batch);
				batch.clear();
			}
		}
		if (!batch.isEmpty()) {
			communityPostRepository.saveAll(batch);
		}

		assertThat(communityPostRepository.countByAuthor_Id(author.getId())).isGreaterThanOrEqualTo(TARGET_POST_COUNT);
	}

	@Test
	@Transactional
	void firstPageListBenchmark() {
		SessionFactory sessionFactory = entityManagerFactory.unwrap(SessionFactory.class);
		Statistics statistics = sessionFactory.getStatistics();
		statistics.setStatisticsEnabled(true);
		statistics.clear();

		var listed = communityPostService.listPublicByPageNumber(viewerUserId, 1, 20, null);

		long sqlCount = statistics.getPrepareStatementCount();
		int count = listed.items().size();
		System.out.printf(
				"BENCHMARK_FIRST_PAGE count=%d hasMore=%s sql=%d%n",
				count,
				listed.hasMore(),
				sqlCount);
		assertThat(count).isEqualTo(20);
		assertThat(listed.hasMore()).isTrue();
	}
}