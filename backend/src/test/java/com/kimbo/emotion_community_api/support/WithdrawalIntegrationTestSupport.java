package com.kimbo.emotion_community_api.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

public final class WithdrawalIntegrationTestSupport {

	private static final Pattern TOKEN_PATTERN = Pattern.compile("\"token\":\"([^\"]+)\"");
	private static final Pattern HEADER_PATTERN = Pattern.compile("\"headerName\":\"([^\"]+)\"");

	private WithdrawalIntegrationTestSupport() {
	}

	public record CsrfWire(String headerName, String token, jakarta.servlet.http.Cookie cookie) {
	}

	public static CsrfWire fetchCsrf(MockMvc mockMvc, MockHttpSession session) throws Exception {
		MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf").session(session)).andReturn();
		String csrfBody = csrfResult.getResponse().getContentAsString();
		Matcher tokenMatcher = TOKEN_PATTERN.matcher(csrfBody);
		Matcher headerMatcher = HEADER_PATTERN.matcher(csrfBody);
		if (!tokenMatcher.find() || !headerMatcher.find()) {
			throw new IllegalStateException("CSRF missing");
		}
		jakarta.servlet.http.Cookie cookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
		if (cookie == null) {
			throw new IllegalStateException("XSRF cookie missing");
		}
		return new CsrfWire(headerMatcher.group(1), tokenMatcher.group(1), cookie);
	}

	public static MockHttpSession signupAndLogin(MockMvc mockMvc, String loginId, String password) throws Exception {
		MockHttpSession session = new MockHttpSession();
		CsrfWire csrf = fetchCsrf(mockMvc, session);
		mockMvc.perform(post("/api/auth/signup")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"loginId\":\""
								+ loginId
								+ "\",\"password\":\""
								+ password
								+ "\",\"nickname\":\"wd\"}"))
				.andExpect(status().isCreated());
		csrf = fetchCsrf(mockMvc, session);
		mockMvc.perform(post("/api/auth/login")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"loginId\":\"" + loginId + "\",\"password\":\"" + password + "\"}"))
				.andExpect(status().isOk());
		return session;
	}

	public static String withdrawBody(String currentPassword, Boolean confirmed) {
		boolean confirm = confirmed == null ? false : confirmed;
		return String.format("{\"currentPassword\":\"%s\",\"confirmed\":%s}", currentPassword, confirm);
	}

	public static ResultActions postWithdraw(
			MockMvc mockMvc,
			MockHttpSession session,
			CsrfWire csrf,
			String body) throws Exception {
		return mockMvc.perform(post("/api/auth/withdraw")
				.session(session)
				.contentType(MediaType.APPLICATION_JSON)
				.cookie(csrf != null ? csrf.cookie() : null)
				.header(csrf != null ? csrf.headerName() : "X-XSRF-TOKEN", csrf != null ? csrf.token() : "")
				.content(body));
	}

	public static long createPost(MockMvc mockMvc, MockHttpSession session, String title, String body)
			throws Exception {
		CsrfWire csrf = fetchCsrf(mockMvc, session);
		String response = mockMvc.perform(post("/api/community/posts")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"title\":\"" + title + "\",\"body\":\"" + body + "\"}"))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return Long.parseLong(response.replaceAll(".*\"id\":(\\d+).*", "$1"));
	}

	public static long createComment(MockMvc mockMvc, MockHttpSession session, long postId, String body, Long parentId)
			throws Exception {
		CsrfWire csrf = fetchCsrf(mockMvc, session);
		String parentPart = parentId == null ? "null" : parentId.toString();
		MvcResult result = mockMvc.perform(post("/api/community/posts/" + postId + "/comments")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"body\":\"" + body + "\",\"parentId\":" + parentPart + "}"))
				.andExpect(status().isCreated())
				.andReturn();
		String response = result.getResponse().getContentAsString();
		return Long.parseLong(response.replaceAll(".*\"id\":(\\d+).*", "$1"));
	}

	public static void createDiary(MockMvc mockMvc, MockHttpSession session, String content) throws Exception {
		CsrfWire csrf = fetchCsrf(mockMvc, session);
		mockMvc.perform(post("/api/diaries")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"content\":\"" + content + "\"}"))
				.andExpect(status().isCreated());
	}

	public static long userIdFromMe(MockMvc mockMvc, MockHttpSession session) throws Exception {
		String body = mockMvc.perform(get("/api/auth/me").session(session))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));
	}
}