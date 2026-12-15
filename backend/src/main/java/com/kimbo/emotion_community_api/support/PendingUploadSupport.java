package com.kimbo.emotion_community_api.support;

import java.time.Clock;
import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class PendingUploadSupport {

	private PendingUploadSupport() {
	}

	public static void assertAttachAllowed(Instant uploadExpiresAt, Clock clock) {
		if (uploadExpiresAt != null && clock.instant().isAfter(uploadExpiresAt)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload has expired");
		}
	}
}