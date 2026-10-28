package com.kimbo.emotion_community_api.exception;

public class GuestAnalyzeRateLimitedException extends RuntimeException {

	private final int retryAfterSeconds;

	public GuestAnalyzeRateLimitedException(int retryAfterSeconds) {
		super("Guest emotion analyze rate limit exceeded");
		this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
	}

	public int retryAfterSeconds() {
		return retryAfterSeconds;
	}
}