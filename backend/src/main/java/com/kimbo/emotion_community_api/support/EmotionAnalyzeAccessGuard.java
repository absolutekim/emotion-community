package com.kimbo.emotion_community_api.support;

import java.util.OptionalInt;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.kimbo.emotion_community_api.exception.GuestAnalyzeRateLimitedException;
import com.kimbo.emotion_community_api.security.AppUserDetails;

import jakarta.servlet.http.HttpServletRequest;

@Component
public class EmotionAnalyzeAccessGuard {

	private final DiaryContentValidator diaryContentValidator;
	private final GuestEmotionAnalyzeRateLimiter guestRateLimiter;

	public EmotionAnalyzeAccessGuard(
			DiaryContentValidator diaryContentValidator,
			GuestEmotionAnalyzeRateLimiter guestRateLimiter) {
		this.diaryContentValidator = diaryContentValidator;
		this.guestRateLimiter = guestRateLimiter;
	}

	public void checkBeforeInference(String trimmedContent, HttpServletRequest httpRequest) {
		diaryContentValidator.validateTrimmedContent(trimmedContent);
		if (!isGuestRequest()) {
			return;
		}
		String clientKey = resolveClientKey(httpRequest);
		OptionalInt retryAfter = guestRateLimiter.tryAcquire(clientKey);
		if (retryAfter.isPresent()) {
			throw new GuestAnalyzeRateLimitedException(retryAfter.getAsInt());
		}
	}

	private static boolean isGuestRequest() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null
				|| !authentication.isAuthenticated()
				|| authentication instanceof AnonymousAuthenticationToken
				|| !(authentication.getPrincipal() instanceof AppUserDetails)) {
			return true;
		}
		return false;
	}

	static String resolveClientKey(HttpServletRequest request) {
		if (request == null) {
			return "unknown";
		}
		String remote = request.getRemoteAddr();
		return remote == null || remote.isBlank() ? "unknown" : remote;
	}
}