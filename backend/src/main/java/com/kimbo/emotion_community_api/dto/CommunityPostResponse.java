package com.kimbo.emotion_community_api.dto;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CommunityPostResponse(
		long id,
		String title,
		String body,
		long authorUserId,
		String authorDisplayName,
		Instant createdAt,
		long recommendCount,
		boolean recommendedByMe,
		String imageViewUrl,
		String authorTodayEmotion,
		String authorAvatarViewUrl,
		boolean authorWithdrawn) {
}