package com.kimbo.emotion_community_api.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "emotion.s3-delete-retry")
public record S3DeleteRetryProperties(
		Duration fixedDelay,
		int batchSize,
		Duration initialBackoff,
		Duration maxBackoff) {

	public S3DeleteRetryProperties {
		if (fixedDelay == null || fixedDelay.isNegative() || fixedDelay.isZero()) {
			fixedDelay = Duration.ofSeconds(60);
		}
		if (batchSize <= 0) {
			batchSize = 50;
		}
		if (initialBackoff == null || initialBackoff.isNegative() || initialBackoff.isZero()) {
			initialBackoff = Duration.ofSeconds(30);
		}
		if (maxBackoff == null || maxBackoff.isNegative() || maxBackoff.isZero()) {
			maxBackoff = Duration.ofHours(1);
		}
	}
}