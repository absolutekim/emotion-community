package com.kimbo.emotion_community_api.exception;

public class PasswordChangeRateLimitedException extends RuntimeException {

	private final int retryAfterSeconds;

	public PasswordChangeRateLimitedException(int retryAfterSeconds) {
		super("Password change rate limit exceeded");
		this.retryAfterSeconds = retryAfterSeconds;
	}

	public int retryAfterSeconds() {
		return retryAfterSeconds;
	}
}