package com.kimbo.emotion_community_api.support;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.kimbo.emotion_community_api.exception.PasswordChangeRateLimitedException;

class PasswordChangeRateLimiterTest {

	@Test
	void userBlocksDoNotAffectOtherUsers() {
		Instant start = Instant.parse("2026-01-01T00:00:00Z");
		Clock clock = Clock.fixed(start, ZoneOffset.UTC);
		PasswordChangeRateLimiter limiter = new PasswordChangeRateLimiter(clock);

		for (int i = 0; i < PasswordChangeRateLimiter.FAILURE_LIMIT; i++) {
			limiter.recordFailure(1L);
		}
		assertThatThrownBy(() -> limiter.assertAllowed(1L)).isInstanceOf(PasswordChangeRateLimitedException.class);
		assertThatCode(() -> limiter.assertAllowed(2L)).doesNotThrowAnyException();
	}

	@Test
	void successfulResetClearsBlock() {
		Instant start = Instant.parse("2026-01-01T00:00:00Z");
		Clock clock = Clock.fixed(start, ZoneOffset.UTC);
		PasswordChangeRateLimiter limiter = new PasswordChangeRateLimiter(clock);
		for (int i = 0; i < PasswordChangeRateLimiter.FAILURE_LIMIT; i++) {
			limiter.recordFailure(9L);
		}
		assertThatThrownBy(() -> limiter.assertAllowed(9L)).isInstanceOf(PasswordChangeRateLimitedException.class);
		limiter.resetFailures(9L);
		assertThatCode(() -> limiter.assertAllowed(9L)).doesNotThrowAnyException();
	}
}