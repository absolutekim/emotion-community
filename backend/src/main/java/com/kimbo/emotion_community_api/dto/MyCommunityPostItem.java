package com.kimbo.emotion_community_api.dto;

import java.time.Instant;

public record MyCommunityPostItem(long id, String title, Instant createdAt) {
}