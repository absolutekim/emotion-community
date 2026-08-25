package com.kimbo.emotion_community_api.service;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.kimbo.emotion_community_api.dto.AnalyzeEmotionResponse;
import com.kimbo.emotion_community_api.exception.EmotionInferenceUnavailableException;
import com.kimbo.emotion_community_api.support.EmotionInferenceOutboundCounter;

@Service
public class EmotionInferenceService {

	private static final Logger log = LoggerFactory.getLogger(EmotionInferenceService.class);

	private final RestClient emotionInferenceRestClient;
	private final EmotionInferenceOutboundCounter outboundCounter;

	public EmotionInferenceService(
			RestClient emotionInferenceRestClient,
			EmotionInferenceOutboundCounter outboundCounter) {
		this.emotionInferenceRestClient = emotionInferenceRestClient;
		this.outboundCounter = outboundCounter;
	}

	public AnalyzeEmotionResponse analyze(String content) {
		outboundCounter.increment();
		log.info("emotion-inference-outbound-call count={}", outboundCounter.get());
		try {
			AnalyzeEmotionResponse response = emotionInferenceRestClient.post()
					.uri("/api/emotions/analyze")
					.contentType(MediaType.APPLICATION_JSON)
					.body(Map.of("content", content))
					.retrieve()
					.body(AnalyzeEmotionResponse.class);

			if (response == null || response.emotion() == null || response.emotion().isBlank()) {
				throw new EmotionInferenceUnavailableException();
			}
			return response;
		}
		catch (RestClientException ex) {
			throw new EmotionInferenceUnavailableException(ex);
		}
	}
}