package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

import com.kimbo.emotion_community_api.dao.CommunityPostCommentRepository;
import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.DiaryRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.AnalyzeEmotionResponse;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.WithdrawRateLimiter;
import com.kimbo.emotion_community_api.support.WithdrawnAuthorContent;

@SpringBootTest(properties = { "spring.session.store-type=none" })
@AutoConfigureMockMvc
class AuthWithdrawalTest {

	private static final Pattern TOKEN_PATTERN = Pattern.compile("\"token\":\"([^\"]+)\"");
	private static final Pattern HEADER_PATTERN = Pattern.compile("\"headerName\":\"([^\"]+)\"");
	private static final String PASSWORD = "password12";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private DiaryRepository diaryRepository;

	@Autowired
	private CommunityPostRepository postRepository;

	@Autowired
	private CommunityPostCommentRepository commentRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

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
	void withdrawSuccessAndPreservesOtherUserComment() throws Exception {
		String userA = "wd_a_" + System.nanoTime();
		String userB = "wd_b_" + System.nanoTime();
		MockHttpSession sessionA = signupAndLogin(userA, PASSWORD);
		MockHttpSession sessionB = signupAndLogin(userB, PASSWORD);

		long postId = createPost(sessionA, "A 글 " + System.nanoTime(), "본문");
		createComment(sessionB, postId, "B 댓글");

		CsrfWire csrf = fetchCsrf(sessionA);
		mockMvc.perform(post("/api/auth/withdraw")
						.session(sessionA)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content(withdrawBody(PASSWORD)))
				.andExpect(status().isNoContent());

		assertThat(userRepository.findByLoginId(userA)).isEmpty();
		var post = postRepository.findById(postId).orElseThrow();
		assertThat(post.isAuthorWithdrawn()).isTrue();
		assertThat(post.getTitle()).isEqualTo(WithdrawnAuthorContent.POST_TITLE);
		assertThat(commentRepository.countByPost_Id(postId)).isEqualTo(1L);

		mockMvc.perform(get("/api/community/posts/" + postId).session(sessionB))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.authorWithdrawn").value(true))
				.andExpect(jsonPath("$.authorDisplayName").value(WithdrawnAuthorContent.AUTHOR_DISPLAY_NAME));

		mockMvc.perform(get("/api/auth/me").session(sessionB)).andExpect(status().isOk());
	}

	@Test
	void wrongPasswordKeepsAccount() throws Exception {
		String loginId = "wd_wrong_" + System.nanoTime();
		MockHttpSession session = signupAndLogin(loginId, PASSWORD);
		CsrfWire csrf = fetchCsrf(session);
		mockMvc.perform(post("/api/auth/withdraw")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content(withdrawBody("badpass99")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("현재 비밀번호가 올바르지 않습니다."));
		assertThat(userRepository.findByLoginId(loginId)).isPresent();
		mockMvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
	}

	@Test
	void confirmRequired() throws Exception {
		MockHttpSession session = signupAndLogin("wd_confirm_" + System.nanoTime(), PASSWORD);
		CsrfWire csrf = fetchCsrf(session);
		mockMvc.perform(post("/api/auth/withdraw")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"currentPassword\":\"password12\",\"confirmed\":false}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void resignupSameLoginIdIsNewUser() throws Exception {
		String loginId = "wd_rejoin_" + System.nanoTime();
		MockHttpSession session = signupAndLogin(loginId, PASSWORD);
		createDiary(session, "일기");
		CsrfWire csrf = fetchCsrf(session);
		mockMvc.perform(post("/api/auth/withdraw")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content(withdrawBody(PASSWORD)))
				.andExpect(status().isNoContent());

		MockHttpSession old = session;
		mockMvc.perform(get("/api/auth/me").session(old)).andExpect(status().isUnauthorized());

		MockHttpSession fresh = signupAndLogin(loginId, PASSWORD);
		User newUser = userRepository.findByLoginId(loginId).orElseThrow();
		assertThat(diaryRepository.findByUser_IdOrderByCreatedAtDescIdDesc(newUser.getId())).isEmpty();
		mockMvc.perform(get("/api/auth/me").session(fresh)).andExpect(status().isOk());
	}

	private long createPost(MockHttpSession session, String title, String body) throws Exception {
		CsrfWire csrf = fetchCsrf(session);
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

	private void createComment(MockHttpSession session, long postId, String body) throws Exception {
		CsrfWire csrf = fetchCsrf(session);
		mockMvc.perform(post("/api/community/posts/" + postId + "/comments")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"body\":\"" + body + "\"}"))
				.andExpect(status().isCreated());
	}

	private void createDiary(MockHttpSession session, String content) throws Exception {
		CsrfWire csrf = fetchCsrf(session);
		mockMvc.perform(post("/api/diaries")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"content\":\"" + content + "\"}"))
				.andExpect(status().isCreated());
	}

	private MockHttpSession signupAndLogin(String loginId, String password) throws Exception {
		MockHttpSession session = new MockHttpSession();
		CsrfWire csrf = fetchCsrf(session);
		mockMvc.perform(post("/api/auth/signup")
						.session(session)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"loginId\":\"" + loginId + "\",\"password\":\"" + password + "\",\"nickname\":\"wd\"}"))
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

	private String withdrawBody(String currentPassword) {
		return String.format("{\"currentPassword\":\"%s\",\"confirmed\":true}", currentPassword);
	}

	private record CsrfWire(String headerName, String token, jakarta.servlet.http.Cookie cookie) {
	}

	private CsrfWire fetchCsrf(MockHttpSession session) throws Exception {
		var csrfResult = mockMvc.perform(get("/api/auth/csrf").session(session)).andReturn();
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
}