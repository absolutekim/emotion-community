package com.kimbo.emotion_community_api.security;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.kimbo.emotion_community_api.dto.AnalyzeEmotionResponse;
import com.kimbo.emotion_community_api.service.EmotionInferenceService;

@SpringBootTest(properties = {
		"spring.profiles.active=",
		"spring.session.store-type=none"
})
@AutoConfigureMockMvc
class CsrfProtectionMvcTest {

	private static final Pattern TOKEN_PATTERN = Pattern.compile("\"token\":\"([^\"]+)\"");
	private static final Pattern HEADER_PATTERN = Pattern.compile("\"headerName\":\"([^\"]+)\"");

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private EmotionInferenceService emotionInferenceService;

	@Test
	void guestEmotionAnalyzeAllowedWithoutCsrfHeader() throws Exception {
		when(emotionInferenceService.analyze(anyString())).thenReturn(new AnalyzeEmotionResponse("중립"));

		mockMvc.perform(post("/api/emotions/analyze")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\":\"테스트 일기\"}"))
				.andExpect(status().isOk());
	}

	@Test
	void diaryCreateRequiresValidCsrfAfterLogin() throws Exception {
		when(emotionInferenceService.analyze(anyString())).thenReturn(new AnalyzeEmotionResponse("행복"));

		MockHttpSession session = new MockHttpSession();
		CsrfWire csrf = fetchCsrf(session);

		String loginId = "csrf_diary_" + System.nanoTime();
		mockMvc.perform(post("/api/auth/signup")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"loginId\":\"" + loginId + "\",\"password\":\"password12\",\"nickname\":\"csrf\"}"))
				.andExpect(status().isCreated());

		csrf = fetchCsrf(session);
		mockMvc.perform(post("/api/auth/login")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"loginId\":\"" + loginId + "\",\"password\":\"password12\"}"))
				.andExpect(status().isOk());

		csrf = fetchCsrf(session);

		mockMvc.perform(post("/api/diaries")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\":\"csrf diary body\"}"))
				.andExpect(status().isForbidden());

		mockMvc.perform(post("/api/diaries")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"content\":\"csrf diary body\"}"))
				.andExpect(status().isCreated());
	}

	private record CsrfWire(String headerName, String token, Cookie cookie) {
	}

	private CsrfWire fetchCsrf(MockHttpSession session) throws Exception {
		MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf").session(session)).andReturn();
		String csrfBody = csrfResult.getResponse().getContentAsString();
		Matcher tokenMatcher = TOKEN_PATTERN.matcher(csrfBody);
		Matcher headerMatcher = HEADER_PATTERN.matcher(csrfBody);
		if (!tokenMatcher.find() || !headerMatcher.find()) {
			throw new IllegalStateException("CSRF token response missing");
		}
		Cookie cookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
		if (cookie == null) {
			throw new IllegalStateException("XSRF-TOKEN cookie missing");
		}
		return new CsrfWire(headerMatcher.group(1), tokenMatcher.group(1), cookie);
	}
}