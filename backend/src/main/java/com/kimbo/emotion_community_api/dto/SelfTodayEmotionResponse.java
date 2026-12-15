package com.kimbo.emotion_community_api.dto;

/**
 * Signed-in user's today emotion for mypage — same rules as community {@code authorTodayEmotion}.
 *
 * @param todayEmotionPublic whether the user opted into public display
 * @param authorTodayEmotion null when private; empty when public but no Korea-day diary; else emotion label
 */
public record SelfTodayEmotionResponse(
		boolean todayEmotionPublic,
		String authorTodayEmotion) {
}