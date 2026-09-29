package com.kimbo.emotion_community_api.controller;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.kimbo.emotion_community_api.service.CommunityPostImageService;
import com.kimbo.emotion_community_api.support.EmotionInferenceOutboundCounter;

@RestController
@RequestMapping("/api/dev")
@ConditionalOnProperty(name = "app.dev-diagnostics", havingValue = "true")
public class DevDiagnosticsController {

	private final EmotionInferenceOutboundCounter outboundCounter;
	private final CommunityPostImageService communityPostImageService;

	public DevDiagnosticsController(
			EmotionInferenceOutboundCounter outboundCounter,
			CommunityPostImageService communityPostImageService) {
		this.outboundCounter = outboundCounter;
		this.communityPostImageService = communityPostImageService;
	}

	@GetMapping("/emotion-inference-call-count")
	public long emotionInferenceCallCount() {
		return outboundCounter.get();
	}

	@PostMapping("/emotion-inference-call-count/reset")
	public void resetEmotionInferenceCallCount() {
		outboundCounter.reset();
	}

	@PostMapping("/retry-orphaned-post-image-deletes")
	public int retryOrphanedPostImageDeletes() {
		return communityPostImageService.retryOrphanedPostImageDeletions();
	}
}