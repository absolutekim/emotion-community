package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.AnalyzeEmotionResponse;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.PasswordChangeRateLimiter;

@SpringBootTest(properties = { "spring.session.store-type=none" })
@AutoConfigureMockMvc
class AuthPasswordChangeTest {

	private static final Pattern TOKEN_PATTERN = Pattern.compile("\"token\":\"([^\"]+)\"");
	private static final Pattern HEADER_PATTERN = Pattern.compile("\"headerName\":\"([^\"]+)\"");
	private static final String OLD_PASSWORD = "password12";
	private static final String NEW_PASSWORD = "newpass99!";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private PasswordChangeRateLimiter passwordChangeRateLimiter;

	@MockitoBean
	private EmotionInferenceService emotionInferenceService;

	@BeforeEach
	void setUp() {
		passwordChangeRateLimiter.resetForTests();
		when(emotionInferenceService.analyze(anyString())).thenReturn(new AnalyzeEmotionResponse("중립"));
	}

	@Test
	void changePasswordSuccessAndOldLoginFailsNewSucceeds() throws Exception {
		String loginId = "pw_chg_ok_" + System.nanoTime();
		MockHttpSession session = signupAndLogin(loginId, OLD_PASSWORD);

		CsrfWire changeCsrf = fetchCsrf(session);
		mockMvc.perform(patch("/api/auth/password")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(changeCsrf.cookie())
						.header(changeCsrf.headerName(), changeCsrf.token())
						.content(changeBody(OLD_PASSWORD, NEW_PASSWORD, NEW_PASSWORD)))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());

		MockHttpSession loginSession = new MockHttpSession();
		CsrfWire csrf = fetchCsrf(loginSession);
		mockMvc.perform(post("/api/auth/login")
						.session(loginSession)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"loginId\":\"" + loginId + "\",\"password\":\"" + OLD_PASSWORD + "\"}"))
				.andExpect(status().isUnauthorized());

		csrf = fetchCsrf(loginSession);
		mockMvc.perform(post("/api/auth/login")
						.session(loginSession)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"loginId\":\"" + loginId + "\",\"password\":\"" + NEW_PASSWORD + "\"}"))
				.andExpect(status().isOk());
	}

	@Test
	void wrongCurrentPasswordKeepsSessionActive() throws Exception {
		String loginId = "pw_wrong_" + System.nanoTime();
		MockHttpSession session = signupAndLogin(loginId, OLD_PASSWORD);
		CsrfWire csrf = fetchCsrf(session);

		mockMvc.perform(patch("/api/auth/password")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content(changeBody("wrongpass9", NEW_PASSWORD, NEW_PASSWORD)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("현재 비밀번호가 올바르지 않습니다."));

		mockMvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
		User user = userRepository.findByLoginId(loginId).orElseThrow();
		assertThat(passwordEncoder.matches(OLD_PASSWORD, user.getPasswordHash())).isTrue();
	}

	@Test
	void samePasswordRejected() throws Exception {
		MockHttpSession session = signupAndLogin("pw_same_" + System.nanoTime(), OLD_PASSWORD);
		CsrfWire csrf = fetchCsrf(session);
		mockMvc.perform(patch("/api/auth/password")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content(changeBody(OLD_PASSWORD, OLD_PASSWORD, OLD_PASSWORD)))
				.andExpect(status().isBadRequest());
	}

	@Test
	void confirmMismatchRejected() throws Exception {
		MockHttpSession session = signupAndLogin("pw_mismatch_" + System.nanoTime(), OLD_PASSWORD);
		CsrfWire csrf = fetchCsrf(session);
		mockMvc.perform(patch("/api/auth/password")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content(changeBody(OLD_PASSWORD, NEW_PASSWORD, "otherpass9")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("새 비밀번호가 일치하지 않습니다."));
	}

	@Test
	void unauthenticatedRejected() throws Exception {
		MockHttpSession session = new MockHttpSession();
		CsrfWire csrf = fetchCsrf(session);
		mockMvc.perform(patch("/api/auth/password")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content(changeBody(OLD_PASSWORD, NEW_PASSWORD, NEW_PASSWORD)))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void csrfRequired() throws Exception {
		MockHttpSession session = signupAndLogin("pw_csrf_" + System.nanoTime(), OLD_PASSWORD);
		mockMvc.perform(patch("/api/auth/password")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.content(changeBody(OLD_PASSWORD, NEW_PASSWORD, NEW_PASSWORD)))
				.andExpect(status().isForbidden());
	}

	@Test
	void otherUserSessionUnaffected() throws Exception {
		String userA = "pw_a_" + System.nanoTime();
		String userB = "pw_b_" + System.nanoTime();
		MockHttpSession sessionA = signupAndLogin(userA, OLD_PASSWORD);
		MockHttpSession sessionB = signupAndLogin(userB, OLD_PASSWORD);
		CsrfWire csrf = fetchCsrf(sessionA);
		mockMvc.perform(patch("/api/auth/password")
						.session(sessionA)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content(changeBody(OLD_PASSWORD, NEW_PASSWORD, NEW_PASSWORD)))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/auth/me").session(sessionB)).andExpect(status().isOk());
	}

	@Test
	void secondSessionForSameUserInvalidatedAfterChange() throws Exception {
		String loginId = "pw_two_sess_" + System.nanoTime();
		MockHttpSession sessionA = signupAndLogin(loginId, OLD_PASSWORD);
		MockHttpSession sessionB = loginOnly(loginId, OLD_PASSWORD);
		mockMvc.perform(get("/api/auth/me").session(sessionB)).andExpect(status().isOk());

		CsrfWire csrf = fetchCsrf(sessionA);
		mockMvc.perform(patch("/api/auth/password")
						.session(sessionA)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content(changeBody(OLD_PASSWORD, NEW_PASSWORD, NEW_PASSWORD)))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/auth/me").session(sessionB)).andExpect(status().isUnauthorized());
	}

	@Test
	void responseBodyNeverContainsPasswordHash() throws Exception {
		String loginId = "pw_noleak_" + System.nanoTime();
		MockHttpSession session = signupAndLogin(loginId, OLD_PASSWORD);
		CsrfWire csrf = fetchCsrf(session);
		MvcResult result = mockMvc.perform(patch("/api/auth/password")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content(changeBody(OLD_PASSWORD, NEW_PASSWORD, NEW_PASSWORD)))
				.andExpect(status().isNoContent())
				.andReturn();
		assertThat(result.getResponse().getContentAsString()).isBlank();
		User user = userRepository.findByLoginId(loginId).orElseThrow();
		assertThat(user.getPasswordHash()).doesNotContain(NEW_PASSWORD);
	}

	@Test
	void passwordUtf8Over72BytesRejected() throws Exception {
		String overBytes = "가".repeat(25);
		MockHttpSession session = signupAndLogin("pw_utf8_" + System.nanoTime(), OLD_PASSWORD);
		CsrfWire csrf = fetchCsrf(session);
		mockMvc.perform(patch("/api/auth/password")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content(changeBody(OLD_PASSWORD, overBytes, overBytes)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("비밀번호는 72바이트(UTF-8) 이하여야 합니다."));
	}

	@Test
	void successfulChangeResetsRateLimitFailures() throws Exception {
		String loginId = "pw_reset_rate_" + System.nanoTime();
		MockHttpSession session = signupAndLogin(loginId, OLD_PASSWORD);
		for (int i = 0; i < 4; i++) {
			CsrfWire csrf = fetchCsrf(session);
			mockMvc.perform(patch("/api/auth/password")
							.session(session)
							.contentType(MediaType.APPLICATION_JSON)
							.cookie(csrf.cookie())
							.header(csrf.headerName(), csrf.token())
							.content(changeBody("badpass99", NEW_PASSWORD, NEW_PASSWORD)))
					.andExpect(status().isBadRequest());
		}
		CsrfWire csrf = fetchCsrf(session);
		mockMvc.perform(patch("/api/auth/password")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content(changeBody(OLD_PASSWORD, NEW_PASSWORD, NEW_PASSWORD)))
				.andExpect(status().isNoContent());

		MockHttpSession afterLogin = loginOnly(loginId, NEW_PASSWORD);
		csrf = fetchCsrf(afterLogin);
		mockMvc.perform(patch("/api/auth/password")
						.session(afterLogin)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content(changeBody("badpass99", NEW_PASSWORD, NEW_PASSWORD)))
				.andExpect(status().isBadRequest());
	}

	@Test
	void rateLimitAfterRepeatedWrongCurrentPassword() throws Exception {
		String loginId = "pw_rate_" + System.nanoTime();
		MockHttpSession session = signupAndLogin(loginId, OLD_PASSWORD);
		for (int i = 0; i < 5; i++) {
			CsrfWire csrf = fetchCsrf(session);
			mockMvc.perform(patch("/api/auth/password")
							.session(session)
							.contentType(MediaType.APPLICATION_JSON)
							.cookie(csrf.cookie())
							.header(csrf.headerName(), csrf.token())
							.content(changeBody("badpass99", NEW_PASSWORD, NEW_PASSWORD)))
					.andExpect(status().isBadRequest());
		}
		CsrfWire csrf = fetchCsrf(session);
		mockMvc.perform(patch("/api/auth/password")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content(changeBody("badpass99", NEW_PASSWORD, NEW_PASSWORD)))
				.andExpect(status().isTooManyRequests());
	}

	private MockHttpSession signupAndLogin(String loginId, String password) throws Exception {
		MockHttpSession session = new MockHttpSession();
		CsrfWire csrf = fetchCsrf(session);
		mockMvc.perform(post("/api/auth/signup")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"loginId\":\"" + loginId + "\",\"password\":\"" + password + "\",\"nickname\":\"pw\"}"))
				.andExpect(status().isCreated());
		csrf = fetchCsrf(session);
		mockMvc.perform(post("/api/auth/login")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"loginId\":\"" + loginId + "\",\"password\":\"" + password + "\"}"))
				.andExpect(status().isOk());
		return session;
	}

	private MockHttpSession loginOnly(String loginId, String password) throws Exception {
		MockHttpSession session = new MockHttpSession();
		CsrfWire csrf = fetchCsrf(session);
		mockMvc.perform(post("/api/auth/login")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"loginId\":\"" + loginId + "\",\"password\":\"" + password + "\"}"))
				.andExpect(status().isOk());
		return session;
	}

	private String changeBody(String current, String newPass, String confirm) {
		return String.format(
				"{\"currentPassword\":\"%s\",\"newPassword\":\"%s\",\"confirmPassword\":\"%s\"}",
				escapeJson(current),
				escapeJson(newPass),
				escapeJson(confirm));
	}

	private static String escapeJson(String value) {
		return value.replace("\\", "\\\\").replace("\"", "\\\"");
	}

	private record CsrfWire(String headerName, String token, jakarta.servlet.http.Cookie cookie) {
	}

	private CsrfWire fetchCsrf(MockHttpSession session) throws Exception {
		MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf").session(session)).andReturn();
		String csrfBody = csrfResult.getResponse().getContentAsString();
		Matcher tokenMatcher = TOKEN_PATTERN.matcher(csrfBody);
		Matcher headerMatcher = HEADER_PATTERN.matcher(csrfBody);
		if (!tokenMatcher.find() || !headerMatcher.find()) {
			throw new IllegalStateException("CSRF token response missing");
		}
		jakarta.servlet.http.Cookie cookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
		if (cookie == null) {
			throw new IllegalStateException("XSRF-TOKEN cookie missing");
		}
		return new CsrfWire(headerMatcher.group(1), tokenMatcher.group(1), cookie);
	}
}