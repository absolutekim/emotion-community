package com.kimbo.emotion_community_api.service;

import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.createComment;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.createPost;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.fetchCsrf;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.postWithdraw;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.signupAndLogin;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.withdrawBody;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

import com.kimbo.emotion_community_api.dao.CommunityPostCommentRepository;
import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dto.AnalyzeEmotionResponse;
import com.kimbo.emotion_community_api.support.WithdrawRateLimiter;
import com.kimbo.emotion_community_api.support.WithdrawnAuthorContent;
import com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.CsrfWire;

@SpringBootTest(properties = { "spring.session.store-type=none" })
@AutoConfigureMockMvc
class AuthWithdrawalCommunityMvcTest {

	private static final String PASSWORD = "password12";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private CommunityPostRepository postRepository;

	@Autowired
	private CommunityPostCommentRepository commentRepository;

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
	void deletesSoloPostWithoutOtherComments() throws Exception {
		String userA = "wd_solo_" + System.nanoTime();
		MockHttpSession sessionA = signupAndLogin(mockMvc, userA, PASSWORD);
		long postId = createPost(mockMvc, sessionA, "solo", "body");
		CsrfWire csrf = fetchCsrf(mockMvc, sessionA);
		postWithdraw(mockMvc, sessionA, csrf, withdrawBody(PASSWORD, true)).andExpect(status().isNoContent());
		assertThat(postRepository.findById(postId)).isEmpty();
	}

	@Test
	void anonymizesPostWhenOtherUserCommentExists() throws Exception {
		String userA = "wd_anon_p_" + System.nanoTime();
		String userB = "wd_anon_b_" + System.nanoTime();
		MockHttpSession sessionA = signupAndLogin(mockMvc, userA, PASSWORD);
		MockHttpSession sessionB = signupAndLogin(mockMvc, userB, PASSWORD);
		long postId = createPost(mockMvc, sessionA, "title keep", "secret body");
		createComment(mockMvc, sessionB, postId, "B comment", null);
		CsrfWire csrf = fetchCsrf(mockMvc, sessionA);
		postWithdraw(mockMvc, sessionA, csrf, withdrawBody(PASSWORD, true)).andExpect(status().isNoContent());
		var post = postRepository.findById(postId).orElseThrow();
		assertThat(post.getAuthor()).isNull();
		assertThat(post.isAuthorWithdrawn()).isTrue();
		mockMvc.perform(get("/api/community/posts/" + postId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.authorWithdrawn").value(true))
				.andExpect(jsonPath("$.title").value(WithdrawnAuthorContent.POST_TITLE));
		String listBody = mockMvc.perform(get("/api/community/posts").session(sessionB))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertThat(listBody).contains("\"id\":" + postId);
		assertThat(listBody).contains("\"authorWithdrawn\":true");
	}

	@Test
	void deletesCommentOnOthersPostWithoutReplies() throws Exception {
		String userA = "wd_c_del_a_" + System.nanoTime();
		String userB = "wd_c_del_b_" + System.nanoTime();
		MockHttpSession sessionA = signupAndLogin(mockMvc, userA, PASSWORD);
		MockHttpSession sessionB = signupAndLogin(mockMvc, userB, PASSWORD);
		long postId = createPost(mockMvc, sessionB, "B post", "body");
		long commentId = createComment(mockMvc, sessionA, postId, "A on B", null);
		CsrfWire csrf = fetchCsrf(mockMvc, sessionA);
		postWithdraw(mockMvc, sessionA, csrf, withdrawBody(PASSWORD, true)).andExpect(status().isNoContent());
		assertThat(commentRepository.findById(commentId)).isEmpty();
		assertThat(postRepository.findById(postId)).isPresent();
	}

	@Test
	void anonymizesCommentWhenOtherUserReplyExists() throws Exception {
		String userA = "wd_c_an_a_" + System.nanoTime();
		String userB = "wd_c_an_b_" + System.nanoTime();
		MockHttpSession sessionA = signupAndLogin(mockMvc, userA, PASSWORD);
		MockHttpSession sessionB = signupAndLogin(mockMvc, userB, PASSWORD);
		long postId = createPost(mockMvc, sessionB, "B post", "body");
		long rootId = createComment(mockMvc, sessionA, postId, "A root", null);
		createComment(mockMvc, sessionB, postId, "B reply", rootId);
		CsrfWire csrf = fetchCsrf(mockMvc, sessionA);
		postWithdraw(mockMvc, sessionA, csrf, withdrawBody(PASSWORD, true)).andExpect(status().isNoContent());
		var root = commentRepository.findById(rootId).orElseThrow();
		assertThat(root.getAuthor()).isNull();
		assertThat(root.isAuthorWithdrawn()).isTrue();
		assertThat(commentRepository.countByPost_Id(postId)).isEqualTo(2L);
		mockMvc.perform(get("/api/community/posts/" + postId + "/comments"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.id==" + rootId + ")].authorWithdrawn").value(true))
				.andExpect(jsonPath("$[?(@.id==" + rootId + ")].body").value(WithdrawnAuthorContent.COMMENT_BODY));
	}

	@Test
	void withdrawnPostBlocksRecommendAndNewComment() throws Exception {
		String userA = "wd_guard_a_" + System.nanoTime();
		String userB = "wd_guard_b_" + System.nanoTime();
		MockHttpSession sessionA = signupAndLogin(mockMvc, userA, PASSWORD);
		MockHttpSession sessionB = signupAndLogin(mockMvc, userB, PASSWORD);
		long postId = createPost(mockMvc, sessionA, "guard", "body");
		createComment(mockMvc, sessionB, postId, "keep", null);
		CsrfWire csrf = fetchCsrf(mockMvc, sessionA);
		postWithdraw(mockMvc, sessionA, csrf, withdrawBody(PASSWORD, true)).andExpect(status().isNoContent());
		csrf = fetchCsrf(mockMvc, sessionB);
		mockMvc.perform(post("/api/community/posts/" + postId + "/recommend")
						.session(sessionB)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token()))
				.andExpect(status().isGone());
		csrf = fetchCsrf(mockMvc, sessionB);
		mockMvc.perform(post("/api/community/posts/" + postId + "/comments")
						.session(sessionB)
						.contentType(MediaType.APPLICATION_JSON)
						.cookie(csrf.cookie())
						.header(csrf.headerName(), csrf.token())
						.content("{\"body\":\"new\",\"parentId\":null}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void otherUserPostBodyUnchangedAfterWithdraw() throws Exception {
		String userA = "wd_other_a_" + System.nanoTime();
		String userB = "wd_other_b_" + System.nanoTime();
		MockHttpSession sessionA = signupAndLogin(mockMvc, userA, PASSWORD);
		MockHttpSession sessionB = signupAndLogin(mockMvc, userB, PASSWORD);
		long postId = createPost(mockMvc, sessionB, "B title intact", "B body intact");
		createComment(mockMvc, sessionA, postId, "A comment", null);
		CsrfWire csrf = fetchCsrf(mockMvc, sessionA);
		postWithdraw(mockMvc, sessionA, csrf, withdrawBody(PASSWORD, true)).andExpect(status().isNoContent());
		mockMvc.perform(get("/api/community/posts/" + postId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("B title intact"))
				.andExpect(jsonPath("$.body").value("B body intact"));
	}
}