package com.kimbo.emotion_community_api.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.kimbo.emotion_community_api.config.GuestEmotionAnalyzeRateLimitProperties;

class GuestEmotionAnalyzeRateLimiterTest {

	@Test
	void allowsRetryAfterWindowElapses() {
		var properties = new GuestEmotionAnalyzeRateLimitProperties(2, Duration.ofSeconds(60));
		MutableClock clock = new MutableClock(Instant.parse("2030-01-01T00:00:00Z"));
		var limiter = new GuestEmotionAnalyzeRateLimiter(properties, clock);
		String ip = "198.51.100.7";

		assertThat(limiter.tryAcquire(ip)).isEmpty();
		assertThat(limiter.tryAcquire(ip)).isEmpty();
		assertThat(limiter.tryAcquire(ip)).isPresent();

		clock.advance(Duration.ofSeconds(61));
		assertThat(limiter.tryAcquire(ip)).isEmpty();
	}

	private static final class MutableClock extends Clock {

		private Instant instant;

		private MutableClock(Instant instant) {
			this.instant = instant;
		}

		void advance(Duration duration) {
			instant = instant.plus(duration);
		}

		@Override
		public ZoneOffset getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(java.time.ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return instant;
		}
	}
}