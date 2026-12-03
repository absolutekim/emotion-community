package com.kimbo.emotion_community_api.support;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.OptionalInt;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.kimbo.emotion_community_api.config.GuestEmotionAnalyzeRateLimitProperties;

@Component
public class GuestEmotionAnalyzeRateLimiter {

	private final GuestEmotionAnalyzeRateLimitProperties properties;
	private final Clock clock;
	private final ConcurrentHashMap<String, Deque<Long>> timestampsByClient = new ConcurrentHashMap<>();

	@Autowired
	public GuestEmotionAnalyzeRateLimiter(GuestEmotionAnalyzeRateLimitProperties properties) {
		this(properties, Clock.systemUTC());
	}

	GuestEmotionAnalyzeRateLimiter(GuestEmotionAnalyzeRateLimitProperties properties, Clock clock) {
		this.properties = properties;
		this.clock = clock;
	}

	/**
	 * @return empty if allowed, otherwise seconds until retry
	 */
	public OptionalInt tryAcquire(String clientKey) {
		if (clientKey == null || clientKey.isBlank()) {
			clientKey = "unknown";
		}
		long now = clock.millis();
		long windowMillis = properties.window().toMillis();
		int limit = properties.perMinute();

		Deque<Long> deque = timestampsByClient.computeIfAbsent(clientKey, key -> new ArrayDeque<>());
		synchronized (deque) {
			pruneOlderThan(deque, now - windowMillis);
			if (deque.size() >= limit) {
				long oldest = deque.peekFirst();
				long retryAfterMillis = windowMillis - (now - oldest);
				int retryAfterSeconds = (int) Math.max(1, (retryAfterMillis + 999) / 1000);
				return OptionalInt.of(retryAfterSeconds);
			}
			deque.addLast(now);
			return OptionalInt.empty();
		}
	}

	private static void pruneOlderThan(Deque<Long> deque, long threshold) {
		while (!deque.isEmpty() && deque.peekFirst() < threshold) {
			deque.removeFirst();
		}
	}

	public void reset() {
		timestampsByClient.clear();
	}
}