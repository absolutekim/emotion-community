package com.kimbo.emotion_community_api.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.OptionalInt;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

import com.kimbo.emotion_community_api.exception.PasswordChangeRateLimitedException;

@Component
public class PasswordChangeRateLimiter {

	static final int FAILURE_LIMIT = 5;
	static final Duration WINDOW = Duration.ofMinutes(10);
	static final Duration BLOCK_DURATION = Duration.ofMinutes(10);

	private final Clock clock;
	private final Map<Long, FailureWindow> failuresByUserId = new ConcurrentHashMap<>();

	public PasswordChangeRateLimiter() {
		this(Clock.systemUTC());
	}

	PasswordChangeRateLimiter(Clock clock) {
		this.clock = clock;
	}

	public void assertAllowed(long userId) {
		purgeExpiredForUser(userId);
		OptionalInt retryAfter = blockedRetryAfterSeconds(userId);
		if (retryAfter.isPresent()) {
			throw new PasswordChangeRateLimitedException(retryAfter.getAsInt());
		}
	}

	public void recordFailure(long userId) {
		Instant now = clock.instant();
		failuresByUserId.compute(userId, (id, current) -> {
			if (current == null || current.windowStartedAt.plus(WINDOW).isBefore(now)) {
				return new FailureWindow(now, 1, null);
			}
			int count = current.failureCount + 1;
			Instant blockedUntil = current.blockedUntil;
			if (count >= FAILURE_LIMIT) {
				blockedUntil = now.plus(BLOCK_DURATION);
			}
			return new FailureWindow(current.windowStartedAt, count, blockedUntil);
		});
	}

	public void resetFailures(long userId) {
		failuresByUserId.remove(userId);
	}

	OptionalInt blockedRetryAfterSeconds(long userId) {
		FailureWindow window = failuresByUserId.get(userId);
		if (window == null || window.blockedUntil == null) {
			return OptionalInt.empty();
		}
		Instant now = clock.instant();
		if (window.blockedUntil.isAfter(now)) {
			long seconds = Duration.between(now, window.blockedUntil).toSeconds();
			return OptionalInt.of((int) Math.max(1, seconds));
		}
		return OptionalInt.empty();
	}

	public void resetForTests() {
		failuresByUserId.clear();
	}

	private void purgeExpiredForUser(long userId) {
		Instant now = clock.instant();
		failuresByUserId.computeIfPresent(userId, (id, window) -> {
			boolean blockExpired = window.blockedUntil != null && !window.blockedUntil.isAfter(now);
			boolean windowExpired = window.windowStartedAt.plus(WINDOW).isBefore(now);
			if (blockExpired && windowExpired) {
				return null;
			}
			if (blockExpired && window.blockedUntil != null) {
				return new FailureWindow(window.windowStartedAt, window.failureCount, null);
			}
			return window;
		});
	}

	private record FailureWindow(Instant windowStartedAt, int failureCount, Instant blockedUntil) {
	}
}