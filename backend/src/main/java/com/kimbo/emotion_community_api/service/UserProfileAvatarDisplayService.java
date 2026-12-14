package com.kimbo.emotion_community_api.service;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.entity.User;

@Service
public class UserProfileAvatarDisplayService {

	private final UserRepository userRepository;
	private final UserProfileAvatarService userProfileAvatarService;

	public UserProfileAvatarDisplayService(
			UserRepository userRepository,
			UserProfileAvatarService userProfileAvatarService) {
		this.userRepository = userRepository;
		this.userProfileAvatarService = userProfileAvatarService;
	}

	@Transactional(readOnly = true)
	public Map<Long, String> resolveAvatarViewUrls(Collection<Long> userIds) {
		if (userIds == null || userIds.isEmpty()) {
			return Map.of();
		}
		Set<Long> uniqueIds = new HashSet<>(userIds);
		Map<Long, String> result = new HashMap<>();
		for (User user : userRepository.findAllById(uniqueIds)) {
			String key = user.getProfileAvatarObjectKey();
			if (key != null && !key.isBlank()) {
				result.put(user.getId(), userProfileAvatarService.presignViewUrl(key));
			}
		}
		return result;
	}

	public String authorAvatarViewUrlForApi(long authorId, Map<Long, String> batch) {
		return batch.get(authorId);
	}

	public String avatarViewUrlForUser(User user) {
		if (user == null) {
			return null;
		}
		String key = user.getProfileAvatarObjectKey();
		if (key == null || key.isBlank()) {
			return null;
		}
		return userProfileAvatarService.presignViewUrl(key);
	}
}