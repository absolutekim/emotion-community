package com.kimbo.emotion_community_api.dto;

import java.util.List;

public record DiaryListPageResponse(List<DiaryResponse> items, boolean hasMore) {
}