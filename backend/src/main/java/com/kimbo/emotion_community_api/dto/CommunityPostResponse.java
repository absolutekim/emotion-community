package com.kimbo.emotion_community_api.dto;

import java.time.Instant;

public record CommunityPostResponse(
		long id,
		String title,
		String body,
		long authorUserId,
		String authorDisplayName,
		Instant createdAt,
		long recommendCount,
		boolean recommendedByMe,
		String imageViewUrl) {
}