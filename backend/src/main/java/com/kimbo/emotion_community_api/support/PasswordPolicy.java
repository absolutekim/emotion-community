package com.kimbo.emotion_community_api.support;

import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class PasswordPolicy {

	public static final int MIN_LENGTH = 8;
	public static final int MAX_LENGTH = 72;
	/** BCrypt only uses the first 72 UTF-8 bytes. */
	public static final int MAX_UTF8_BYTES = 72;

	private PasswordPolicy() {
	}

	public static void validateNewPassword(String password) {
		if (password == null || password.isEmpty()) {
			throw validation("비밀번호를 입력해 주세요.");
		}
		if (password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
			throw validation("비밀번호는 8자 이상 72자 이하여야 합니다.");
		}
		if (password.getBytes(StandardCharsets.UTF_8).length > MAX_UTF8_BYTES) {
			throw validation("비밀번호는 72바이트(UTF-8) 이하여야 합니다.");
		}
	}

	private static ResponseStatusException validation(String message) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
	}
}