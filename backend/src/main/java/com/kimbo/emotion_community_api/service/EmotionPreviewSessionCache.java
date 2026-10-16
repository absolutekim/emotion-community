package com.kimbo.emotion_community_api.service;

import java.io.Serializable;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.kimbo.emotion_community_api.config.EmotionPreviewProperties;
import com.kimbo.emotion_community_api.support.ContentTextHash;

import jakarta.servlet.http.HttpSession;

@Component
public class EmotionPreviewSessionCache {

	public static final String SESSION_ATTRIBUTE = "emotionPreviewSessionCache";

	private final Duration ttl;

	public EmotionPreviewSessionCache(EmotionPreviewProperties properties) {
		this.ttl = properties.ttl();
	}

	public record Entry(long userId, String contentHash, String emotion, Instant expiresAt) implements Serializable {
		private static final long serialVersionUID = 1L;
	}

	public void storeSuccessfulPreview(HttpSession session, long userId, String trimmedContent, String emotion) {
		Entry entry = new Entry(
				userId,
				ContentTextHash.sha256Hex(trimmedContent),
				emotion,
				Instant.now().plus(ttl));
		session.setAttribute(SESSION_ATTRIBUTE, entry);
	}

	public Optional<String> consumeMatchingEmotion(HttpSession session, long userId, String trimmedContent) {
		Object raw = session.getAttribute(SESSION_ATTRIBUTE);
		if (!(raw instanceof Entry entry)) {
			return Optional.empty();
		}
		if (entry.userId() != userId) {
			return Optional.empty();
		}
		if (Instant.now().isAfter(entry.expiresAt())) {
			session.removeAttribute(SESSION_ATTRIBUTE);
			return Optional.empty();
		}
		String hash = ContentTextHash.sha256Hex(trimmedContent);
		if (!entry.contentHash().equals(hash)) {
			return Optional.empty();
		}
		session.removeAttribute(SESSION_ATTRIBUTE);
		return Optional.of(entry.emotion());
	}

	public void clear(HttpSession session) {
		session.removeAttribute(SESSION_ATTRIBUTE);
	}
}