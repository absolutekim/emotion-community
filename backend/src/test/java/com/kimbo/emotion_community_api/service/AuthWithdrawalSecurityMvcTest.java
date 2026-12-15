package com.kimbo.emotion_community_api.service;

import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.fetchCsrf;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.postWithdraw;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.signupAndLogin;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.withdrawBody;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.AnalyzeEmotionResponse;
import com.kimbo.emotion_community_api.support.WithdrawRateLimiter;
import com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.CsrfWire;

@SpringBootTest(properties = { "spring.session.store-type=none" })
@AutoConfigureMockMvc
class AuthWithdrawalSecurityMvcTest {

	private static final String PASSWORD = "password12";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private WithdrawRateLimiter withdrawRateLimiter;

	@MockitoBean
	private EmotionInferenceService emotionInferenceService;

	@BeforeEach
	void setUp() {
		withdrawRateLimiter.resetForTests();
		when(emotionInferenceService.analyze(anyString())).thenReturn(new AnalyzeEmotionResponse("중립"));
	}

	@Test
	void unauthenticatedRejected() throws Exception {
		MockHttpSession session = new MockHttpSession();
		CsrfWire csrf = fetchCsrf(mockMvc, session);
		postWithdraw(mockMvc, session, csrf, withdrawBody(PASSWORD, true)).andExpect(status().isUnauthorized());
	}

	@Test
	void csrfRequired() throws Exception {
		MockHttpSession session = signupAndLogin(mockMvc, "wd_csrf_" + System.nanoTime(), PASSWORD);
		mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/auth/withdraw")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.content(withdrawBody(PASSWORD, true)))
				.andExpect(status().isForbidden());
	}

	@Test
	void invalidCsrfTokenRejected() throws Exception {
		MockHttpSession session = signupAndLogin(mockMvc, "wd_badcsrf_" + System.nanoTime(), PASSWORD);
		CsrfWire csrf = fetchCsrf(mockMvc, session);
		postWithdraw(mockMvc, session, new CsrfWire(csrf.headerName(), "invalid-token-value", csrf.cookie()),
						withdrawBody(PASSWORD, true))
				.andExpect(status().isForbidden());
	}

	@Test
	void emptyPasswordRejected() throws Exception {
		MockHttpSession session = signupAndLogin(mockMvc, "wd_empty_pw_" + System.nanoTime(), PASSWORD);
		CsrfWire csrf = fetchCsrf(mockMvc, session);
		postWithdraw(mockMvc, session, csrf, withdrawBody("", true))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("비밀번호를 입력해 주세요."));
	}

	@Test
	void nullPasswordRejected() throws Exception {
		MockHttpSession session = signupAndLogin(mockMvc, "wd_null_pw_" + System.nanoTime(), PASSWORD);
		CsrfWire csrf = fetchCsrf(mockMvc, session);
		postWithdraw(mockMvc, session, csrf, "{\"confirmed\":true}")
				.andExpect(status().isBadRequest());
	}

	@Test
	void confirmedMissingRejected() throws Exception {
		MockHttpSession session = signupAndLogin(mockMvc, "wd_nomiss_" + System.nanoTime(), PASSWORD);
		CsrfWire csrf = fetchCsrf(mockMvc, session);
		postWithdraw(mockMvc, session, csrf, "{\"currentPassword\":\"" + PASSWORD + "\"}")
				.andExpect(status().isBadRequest());
	}

	@Test
	void rateLimitAfterRepeatedWrongPassword() throws Exception {
		String loginId = "wd_rate_" + System.nanoTime();
		MockHttpSession session = signupAndLogin(mockMvc, loginId, PASSWORD);
		for (int i = 0; i < 5; i++) {
			CsrfWire csrf = fetchCsrf(mockMvc, session);
			postWithdraw(mockMvc, session, csrf, withdrawBody("wrongpass9", true)).andExpect(status().isBadRequest());
		}
		CsrfWire csrf = fetchCsrf(mockMvc, session);
		postWithdraw(mockMvc, session, csrf, withdrawBody("wrongpass9", true)).andExpect(status().isTooManyRequests());
		assertThat(userRepository.findByLoginId(loginId)).isPresent();
		mockMvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
	}

	@Test
	void duplicateWithdrawAfterSuccessIsUnauthorized() throws Exception {
		MockHttpSession session = signupAndLogin(mockMvc, "wd_dup_" + System.nanoTime(), PASSWORD);
		CsrfWire csrf = fetchCsrf(mockMvc, session);
		postWithdraw(mockMvc, session, csrf, withdrawBody(PASSWORD, true)).andExpect(status().isNoContent());
		csrf = fetchCsrf(mockMvc, session);
		postWithdraw(mockMvc, session, csrf, withdrawBody(PASSWORD, true)).andExpect(status().isUnauthorized());
	}
}