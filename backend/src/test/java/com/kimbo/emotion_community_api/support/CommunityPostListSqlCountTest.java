package com.kimbo.emotion_community_api.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
@Transactional
class CommunityPostListSqlCountTest {

	private static final int SEEDED_POST_COUNT = 3;

	@Autowired
	private CommunityPostService communityPostService;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private CommunityPostRepository communityPostRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private S3Presigner s3Presigner;

	private User author;

	@BeforeEach
	void stubS3ForList() throws Exception {
		S3PresignTestSupport.stubListPublicPresign(s3Presigner);
	}

	@BeforeEach
	void seedPosts() {
		String loginId = "list_sql_" + System.nanoTime();
		author = userRepository.save(new User(loginId, passwordEncoder.encode("password12")));
		for (int i = 0; i < SEEDED_POST_COUNT; i++) {
			communityPostRepository.save(new CommunityPost(author, "t" + i, "b" + i));
		}
	}

	@Test
	void listPublicUsesBoundedStatementCountForViewer() {
		SessionFactory sessionFactory = entityManagerFactory.unwrap(SessionFactory.class);
		Statistics statistics = sessionFactory.getStatistics();
		statistics.setStatisticsEnabled(true);
		statistics.clear();

		var listed = communityPostService.listPublicByPageNumber(author.getId(), 1, 20, null);

		long sqlCount = statistics.getPrepareStatementCount();
		assertThat(listed.items()).hasSizeGreaterThanOrEqualTo(Math.min(SEEDED_POST_COUNT, 20));
		assertThat(sqlCount).isLessThanOrEqualTo(7);
	}

	@Test
	void legacyFindAllIsSingleSelect() {
		SessionFactory sessionFactory = entityManagerFactory.unwrap(SessionFactory.class);
		Statistics statistics = sessionFactory.getStatistics();
		statistics.setStatisticsEnabled(true);
		statistics.clear();

		communityPostRepository.findAllByOrderByCreatedAtDescIdDesc();

		assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
	}
}