package com.kimbo.emotion_community_api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "diary.content")
public record DiaryContentProperties(int maxChars) {

	public static final int DEFAULT_MAX_CHARS = 4000;

	public DiaryContentProperties {
		if (maxChars < 1) {
			maxChars = DEFAULT_MAX_CHARS;
		}
	}
}