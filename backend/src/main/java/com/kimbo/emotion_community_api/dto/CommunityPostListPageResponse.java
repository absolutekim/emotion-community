package com.kimbo.emotion_community_api.dto;

import java.util.List;

public record CommunityPostListPageResponse(List<CommunityPostResponse> items, boolean hasMore) {
}