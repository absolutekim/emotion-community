package com.kimbo.emotion_community_api.security;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.session.SessionRepository;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = {
		"spring.session.store-type=redis",
		"spring.data.redis.host=${REDIS_HOST:127.0.0.1}",
		"spring.data.redis.port=${REDIS_PORT:6380}",
		"spring.autoconfigure.exclude=",
		"emotion.inference.base-url=http://127.0.0.1:9",
		"emotion.inference.connect-timeout=5s",
		"emotion.inference.read-timeout=60s"
})
@ActiveProfiles({ "test", "redis" })
class RedisSessionRepositoryBeanIntegrationTest {

	@Autowired
	private SessionRepository<?> sessionRepository;

	@Test
	void sessionRepositoryBeanIsRedisBacked() {
		String className = sessionRepository.getClass().getName();
		assertThat(className).contains("org.springframework.session.data.redis.Redis");
	}
}