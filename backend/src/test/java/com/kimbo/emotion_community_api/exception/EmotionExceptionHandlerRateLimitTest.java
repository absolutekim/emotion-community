package com.kimbo.emotion_community_api.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class EmotionExceptionHandlerRateLimitTest {

	@Test
	void retryAfterHeaderOnGuestRateLimit() {
		var handler = new EmotionExceptionHandler();
		var response = handler.handleGuestRateLimit(new GuestAnalyzeRateLimitedException(15));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
		assertThat(response.getHeaders().getFirst("Retry-After")).isEqualTo("15");
	}
}