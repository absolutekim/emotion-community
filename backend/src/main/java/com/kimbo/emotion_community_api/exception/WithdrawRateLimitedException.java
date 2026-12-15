package com.kimbo.emotion_community_api.exception;

public class WithdrawRateLimitedException extends RuntimeException {

	private final int retryAfterSeconds;

	public WithdrawRateLimitedException(int retryAfterSeconds) {
		super("Withdraw rate limited");
		this.retryAfterSeconds = retryAfterSeconds;
	}

	public int retryAfterSeconds() {
		return retryAfterSeconds;
	}
}