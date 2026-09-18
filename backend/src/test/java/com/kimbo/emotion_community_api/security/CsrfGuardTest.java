package com.kimbo.emotion_community_api.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.springframework.web.server.ResponseStatusException;

class CsrfGuardTest {

	@Test
	void rejectsWhenCsrfTokenAttributeMissing() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addHeader("X-XSRF-TOKEN", "not-valid");

		assertThatThrownBy(() -> CsrfGuard.requireMatchingHeader(request))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
				.isEqualTo(HttpStatus.FORBIDDEN.value());
	}

	@Test
	void rejectsBlankHeaderWhenTokenPresent() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		CsrfToken token = new DefaultCsrfToken("X-XSRF-TOKEN", "_csrf", "good-token");
		request.setAttribute(CsrfToken.class.getName(), token);

		assertThatThrownBy(() -> CsrfGuard.requireMatchingHeader(request))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
				.isEqualTo(HttpStatus.FORBIDDEN.value());
	}

	@Test
	void rejectsMismatchedToken() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		CsrfToken token = new DefaultCsrfToken("X-XSRF-TOKEN", "_csrf", "good-token");
		request.setAttribute(CsrfToken.class.getName(), token);
		request.addHeader("X-XSRF-TOKEN", "wrong-token");

		assertThatThrownBy(() -> CsrfGuard.requireMatchingHeader(request))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
				.isEqualTo(HttpStatus.FORBIDDEN.value());
	}

	@Test
	void acceptsMatchingToken() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		CsrfToken token = new DefaultCsrfToken("X-XSRF-TOKEN", "_csrf", "good-token");
		request.setAttribute(CsrfToken.class.getName(), token);
		request.addHeader("X-XSRF-TOKEN", "good-token");

		assertThatCode(() -> CsrfGuard.requireMatchingHeader(request)).doesNotThrowAnyException();
	}
}