package com.kimbo.emotion_community_api.support;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.config.DiaryContentProperties;

@Component
public class DiaryContentValidator {

	private final DiaryContentProperties properties;

	public DiaryContentValidator(DiaryContentProperties properties) {
		this.properties = properties;
	}

	public int maxChars() {
		return properties.maxChars();
	}

	public void validateTrimmedContent(String trimmed) {
		if (trimmed == null || trimmed.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Content must not be blank");
		}
		if (trimmed.length() > properties.maxChars()) {
			throw new ResponseStatusException(
					HttpStatus.BAD_REQUEST,
					"Content exceeds maximum length of " + properties.maxChars() + " characters");
		}
	}
}