package com.kimbo.emotion_community_api.dto;

import java.time.Instant;

public record CommunityPostSummaryResponse(
		long id,
		String title,
		String authorDisplayName,
		Instant createdAt) {
}