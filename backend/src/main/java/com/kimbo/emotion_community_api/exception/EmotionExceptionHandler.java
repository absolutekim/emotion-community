package com.kimbo.emotion_community_api.exception;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class EmotionExceptionHandler {

	@ExceptionHandler(WithdrawRateLimitedException.class)
	public ResponseEntity<MapBody> handleWithdrawRateLimit(WithdrawRateLimitedException ex) {
		HttpHeaders headers = new HttpHeaders();
		headers.add(HttpHeaders.RETRY_AFTER, String.valueOf(ex.retryAfterSeconds()));
		return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
				.headers(headers)
				.body(new MapBody("회원 탈퇴 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요."));
	}

	@ExceptionHandler(PasswordChangeRateLimitedException.class)
	public ResponseEntity<MapBody> handlePasswordChangeRateLimit(PasswordChangeRateLimitedException ex) {
		HttpHeaders headers = new HttpHeaders();
		headers.add(HttpHeaders.RETRY_AFTER, String.valueOf(ex.retryAfterSeconds()));
		return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
				.headers(headers)
				.body(new MapBody("비밀번호 변경 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요."));
	}

	@ExceptionHandler(GuestAnalyzeRateLimitedException.class)
	public ResponseEntity<MapBody> handleGuestRateLimit(GuestAnalyzeRateLimitedException ex) {
		HttpHeaders headers = new HttpHeaders();
		headers.add(HttpHeaders.RETRY_AFTER, String.valueOf(ex.retryAfterSeconds()));
		return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
				.headers(headers)
				.body(new MapBody(
						"Too many emotion analyze requests. Retry after " + ex.retryAfterSeconds() + " seconds."));
	}

	@ExceptionHandler(EmotionInferenceUnavailableException.class)
	public ResponseEntity<MapBody> handleUnavailable(EmotionInferenceUnavailableException ex) {
		return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
				.body(new MapBody("Emotion inference service is unavailable"));
	}

	@ExceptionHandler(DuplicateLoginIdException.class)
	public ResponseEntity<MapBody> handleDuplicateLoginId(DuplicateLoginIdException ex) {
		return ResponseEntity.status(HttpStatus.CONFLICT).body(new MapBody(ex.getMessage()));
	}

	@ExceptionHandler(BadCredentialsException.class)
	public ResponseEntity<MapBody> handleBadCredentials(BadCredentialsException ex) {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
				.body(new MapBody("Invalid login id or password"));
	}

	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<?> handleResponseStatus(ResponseStatusException ex) {
		String reason = ex.getReason();
		if (reason != null && !reason.isBlank()) {
			return ResponseEntity.status(ex.getStatusCode()).body(new MapBody(reason));
		}
		return ResponseEntity.status(ex.getStatusCode()).build();
	}

	private record MapBody(String message) {
	}
}