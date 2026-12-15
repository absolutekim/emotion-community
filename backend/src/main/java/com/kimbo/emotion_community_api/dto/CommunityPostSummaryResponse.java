package com.kimbo.emotion_community_api.dto;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CommunityPostSummaryResponse(
		long id,
		String title,
		String authorDisplayName,
		Instant createdAt,
		String authorTodayEmotion,
		String authorAvatarViewUrl,
		boolean authorWithdrawn) {
}