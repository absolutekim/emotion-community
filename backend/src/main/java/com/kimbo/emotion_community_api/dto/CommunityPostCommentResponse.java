package com.kimbo.emotion_community_api.dto;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CommunityPostCommentResponse(
		long id,
		long postId,
		Long parentId,
		String body,
		long authorUserId,
		String authorDisplayName,
		Instant createdAt,
		boolean deleted,
		String authorTodayEmotion,
		String authorAvatarViewUrl,
		boolean authorWithdrawn) {
}