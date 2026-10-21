package com.kimbo.emotion_community_api.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "emotion.guest-analyze.rate-limit")
public record GuestEmotionAnalyzeRateLimitProperties(int perMinute, Duration window) {

	public static final int DEFAULT_PER_MINUTE = 10;

	public GuestEmotionAnalyzeRateLimitProperties {
		if (perMinute < 1) {
			perMinute = DEFAULT_PER_MINUTE;
		}
		if (window == null || window.isNegative() || window.isZero()) {
			window = Duration.ofMinutes(1);
		}
	}
}