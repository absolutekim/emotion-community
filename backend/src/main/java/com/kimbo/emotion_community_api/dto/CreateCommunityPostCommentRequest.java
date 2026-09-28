package com.kimbo.emotion_community_api.dto;

import jakarta.validation.constraints.NotNull;

public record CreateCommunityPostCommentRequest(@NotNull String body, Long parentId) {
	public CreateCommunityPostCommentRequest(String body) {
		this(body, null);
	}
}