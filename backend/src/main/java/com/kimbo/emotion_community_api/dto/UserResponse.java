package com.kimbo.emotion_community_api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record UserResponse(
		Long id,
		String loginId,
		String nickname,
		boolean todayEmotionPublic,
		String avatarViewUrl,
		String backgroundViewUrl) {
}