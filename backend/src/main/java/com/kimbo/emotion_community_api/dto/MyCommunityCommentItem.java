package com.kimbo.emotion_community_api.dto;

import java.time.Instant;

public record MyCommunityCommentItem(
		long id,
		long postId,
		String postTitle,
		String bodyPreview,
		Instant createdAt) {
}