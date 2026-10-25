package com.kimbo.emotion_community_api.controller;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.kimbo.emotion_community_api.dto.AnalyzeEmotionRequest;
import com.kimbo.emotion_community_api.dto.AnalyzeEmotionResponse;
import com.kimbo.emotion_community_api.exception.EmotionInferenceUnavailableException;
import com.kimbo.emotion_community_api.security.AppUserDetails;
import com.kimbo.emotion_community_api.service.EmotionInferenceService;
import com.kimbo.emotion_community_api.service.EmotionPreviewSessionCache;
import com.kimbo.emotion_community_api.support.EmotionAnalyzeAccessGuard;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/emotions")
public class EmotionController {

	private final EmotionInferenceService emotionInferenceService;
	private final EmotionPreviewSessionCache previewSessionCache;
	private final EmotionAnalyzeAccessGuard analyzeAccessGuard;

	public EmotionController(
			EmotionInferenceService emotionInferenceService,
			EmotionPreviewSessionCache previewSessionCache,
			EmotionAnalyzeAccessGuard analyzeAccessGuard) {
		this.emotionInferenceService = emotionInferenceService;
		this.previewSessionCache = previewSessionCache;
		this.analyzeAccessGuard = analyzeAccessGuard;
	}

	@PostMapping("/analyze")
	public AnalyzeEmotionResponse analyze(
			@Valid @RequestBody AnalyzeEmotionRequest request,
			HttpServletRequest httpRequest) {
		String trimmed = request.content().trim();
		analyzeAccessGuard.checkBeforeInference(trimmed, httpRequest);
		AnalyzeEmotionResponse response;
		try {
			response = emotionInferenceService.analyze(trimmed);
		}
		catch (EmotionInferenceUnavailableException ex) {
			throw ex;
		}
		maybeStorePreview(httpRequest, trimmed, response.emotion());
		return response;
	}

	private void maybeStorePreview(HttpServletRequest httpRequest, String trimmedContent, String emotion) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null
				|| !authentication.isAuthenticated()
				|| authentication instanceof AnonymousAuthenticationToken
				|| !(authentication.getPrincipal() instanceof AppUserDetails principal)) {
			return;
		}
		var session = httpRequest.getSession(false);
		if (session == null) {
			return;
		}
		previewSessionCache.storeSuccessfulPreview(session, principal.getUser().getId(), trimmedContent, emotion);
	}
}