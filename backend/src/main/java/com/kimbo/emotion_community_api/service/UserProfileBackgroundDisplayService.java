package com.kimbo.emotion_community_api.service;

import org.springframework.stereotype.Service;

import com.kimbo.emotion_community_api.entity.User;

@Service
public class UserProfileBackgroundDisplayService {

	private final UserProfileBackgroundService userProfileBackgroundService;

	public UserProfileBackgroundDisplayService(UserProfileBackgroundService userProfileBackgroundService) {
		this.userProfileBackgroundService = userProfileBackgroundService;
	}

	/** Mypage-only presigned URL; never expose on community APIs. */
	public String backgroundViewUrlForUser(User user) {
		if (user == null) {
			return null;
		}
		String key = user.getProfileBackgroundObjectKey();
		if (key == null || key.isBlank()) {
			return null;
		}
		return userProfileBackgroundService.presignViewUrl(key);
	}
}