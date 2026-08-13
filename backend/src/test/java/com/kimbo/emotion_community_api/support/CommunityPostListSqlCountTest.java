package com.kimbo.emotion_community_api.support;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.service.CommunityPostService;

import jakarta.persistence.EntityManagerFactory;

@SpringBootTest
@Transactional
class CommunityPostListSqlCountTest {

	@Autowired
	private CommunityPostService communityPostService;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private CommunityPostRepository communityPostRepository;

	@Test
	void measureLegacyListPublicStatementCount() {
		SessionFactory sessionFactory = entityManagerFactory.unwrap(SessionFactory.class);
		Statistics statistics = sessionFactory.getStatistics();
		statistics.setStatisticsEnabled(true);
		statistics.clear();

		communityPostRepository.findAllByOrderByCreatedAtDescIdDesc();

		long sqlCount = statistics.getPrepareStatementCount();
		System.out.println("LIST_LEGACY_SQL_COUNT=" + sqlCount);
	}

	@Test
	void measureListPublicStatementCount() {
		SessionFactory sessionFactory = entityManagerFactory.unwrap(SessionFactory.class);
		Statistics statistics = sessionFactory.getStatistics();
		statistics.setStatisticsEnabled(true);
		statistics.clear();

		Long viewerId = userRepository.findByLoginId("community_verify_a").map(u -> u.getId()).orElse(null);
		var listed = communityPostService.listPublic(viewerId);

		long sqlCount = statistics.getPrepareStatementCount();
		System.out.println("LIST_PUBLIC_SQL_COUNT=" + sqlCount);
		System.out.println("LIST_PUBLIC_POST_COUNT=" + listed.size());
	}
}