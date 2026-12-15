package com.kimbo.emotion_community_api.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class PasswordPolicyTest {

	@Test
	void acceptsUtf8BoundaryWithin72Bytes() {
		String password = "가".repeat(24);
		assertThat(password.getBytes(StandardCharsets.UTF_8).length).isEqualTo(72);
		assertThatCode(() -> PasswordPolicy.validateNewPassword(password)).doesNotThrowAnyException();
	}

	@Test
	void rejectsUtf8Over72BytesWhileUnder72Chars() {
		String password = "가".repeat(25);
		assertThat(password.length()).isLessThanOrEqualTo(PasswordPolicy.MAX_LENGTH);
		assertThat(password.getBytes(StandardCharsets.UTF_8).length).isGreaterThan(PasswordPolicy.MAX_UTF8_BYTES);
		assertThatThrownBy(() -> PasswordPolicy.validateNewPassword(password))
				.isInstanceOf(ResponseStatusException.class)
				.hasMessageContaining("72바이트");
	}

	@Test
	void acceptsMixedKoreanAndAscii() {
		String password = "pass1234가나다";
		assertThatCode(() -> PasswordPolicy.validateNewPassword(password)).doesNotThrowAnyException();
	}

	@Test
	void rejectsShorterThanMinLength() {
		assertThatThrownBy(() -> PasswordPolicy.validateNewPassword("short1"))
				.isInstanceOf(ResponseStatusException.class);
	}
}