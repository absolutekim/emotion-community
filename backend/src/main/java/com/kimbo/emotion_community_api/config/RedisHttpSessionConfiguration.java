package com.kimbo.emotion_community_api.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisHttpSession;

@Configuration
@Profile("redis")
@EnableRedisHttpSession
public class RedisHttpSessionConfiguration {

	@Bean
	LettuceConnectionFactory redisConnectionFactory(
			@Value("${spring.data.redis.host}") String host,
			@Value("${spring.data.redis.port}") int port) {
		RedisStandaloneConfiguration standalone = new RedisStandaloneConfiguration(host, port);
		return new LettuceConnectionFactory(standalone);
	}
}