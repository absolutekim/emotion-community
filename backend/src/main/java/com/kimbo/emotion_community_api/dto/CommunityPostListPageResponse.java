package com.kimbo.emotion_community_api.dto;

import java.util.List;

public record CommunityPostListPageResponse(
		List<CommunityPostSummaryResponse> items,
		boolean hasMore,
		Boolean hasMoreNewer,
		int page,
		int pageSize,
		long totalCount,
		int totalPages) {

	public CommunityPostListPageResponse(List<CommunityPostSummaryResponse> items, boolean hasMore) {
		this(items, hasMore, null, 1, items.size(), items.size(), items.isEmpty() ? 0 : 1);
	}

	public static CommunityPostListPageResponse empty(int pageSize) {
		return new CommunityPostListPageResponse(List.of(), false, null, 1, pageSize, 0, 0);
	}
}