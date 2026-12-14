package com.kimbo.emotion_community_api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record UserProfileAvatarUploadRequest(
		@NotBlank String contentType,
		@Positive long contentLength) {
}