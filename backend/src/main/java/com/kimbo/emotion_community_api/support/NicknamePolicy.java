package com.kimbo.emotion_community_api.support;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.entity.User;

public final class NicknamePolicy {

	public static final int MIN_LENGTH = 2;
	public static final int MAX_LENGTH = 20;
	public static final String PUBLIC_FALLBACK = "회원";
	public static final String INVALID_MESSAGE = "닉네임은 2자 이상 20자 이하여야 합니다.";

	private NicknamePolicy() {
	}

	public static String normalizeAndValidate(String raw) {
		String nickname = raw == null ? "" : raw.trim();
		if (nickname.length() < MIN_LENGTH || nickname.length() > MAX_LENGTH) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_MESSAGE);
		}
		return nickname;
	}

	public static String publicDisplayName(User user) {
		String nickname = user.getNickname();
		if (nickname != null && !nickname.isBlank()) {
			return nickname;
		}
		return PUBLIC_FALLBACK;
	}
}