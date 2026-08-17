package com.kimbo.emotion_community_api.dto;

import java.time.Instant;

public record CommunityReplyNotificationItem(
		long id,
		boolean read,
		String actorDisplayName,
		String postTitle,
		Instant createdAt,
		boolean navigable,
		Long postId,
		Long replyCommentId) {
}