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

@Service
public class EmotionInferenceService {

	private static final Logger log = LoggerFactory.getLogger(EmotionInferenceService.class);

	private final RestClient emotionInferenceRestClient;

	public EmotionInferenceService(RestClient emotionInferenceRestClient) {
		this.emotionInferenceRestClient = emotionInferenceRestClient;
	}

	public AnalyzeEmotionResponse analyze(String content) {
		log.debug("emotion-inference-outbound-call");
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