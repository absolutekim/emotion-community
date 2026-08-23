package com.kimbo.emotion_community_api.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "community.post-image")
public record CommunityPostImageProperties(
		String bucket,
		String region,
		long maxBytes,
		Duration presignPutDuration,
		Duration presignGetDuration,
		String keyPrefix) {

	public CommunityPostImageProperties {
		if (keyPrefix == null || keyPrefix.isBlank()) {
			keyPrefix = "community-posts/";
		}
		if (!keyPrefix.endsWith("/")) {
			keyPrefix = keyPrefix + "/";
		}
	}
}