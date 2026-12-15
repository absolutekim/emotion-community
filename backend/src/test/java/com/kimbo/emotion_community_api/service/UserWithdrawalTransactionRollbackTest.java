package com.kimbo.emotion_community_api.service;

import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.createDiary;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.createPost;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.fetchCsrf;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.postWithdraw;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.signupAndLogin;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.userIdFromMe;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.withdrawBody;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.DiaryRepository;
import com.kimbo.emotion_community_api.dao.S3PendingObjectDeleteRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.AnalyzeEmotionResponse;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.WithdrawRateLimiter;
import com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.CsrfWire;

@SpringBootTest(properties = { "spring.session.store-type=none" })
@AutoConfigureMockMvc
class UserWithdrawalTransactionRollbackTest {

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
	private WithdrawRateLimiter withdrawRateLimiter;

	@MockitoSpyBean
	private UserRepository userRepositorySpy;

	@MockitoBean
	private EmotionInferenceService emotionInferenceService;

	@MockitoBean
	private S3ObjectDeleteQueueService s3ObjectDeleteQueueService;

	@MockitoBean
	private ApplicationEventPublisher applicationEventPublisher;

	@BeforeEach
	void setUp() {
		withdrawRateLimiter.resetForTests();
		when(emotionInferenceService.analyze(org.mockito.ArgumentMatchers.anyString()))
				.thenReturn(new AnalyzeEmotionResponse("중립"));
	}

	@Test
	void failureDuringUserDeleteRollsBackDataAndSkipsS3AndEvents() throws Exception {
		String loginId = "wd_rb_" + System.nanoTime();
		MockHttpSession session = signupAndLogin(mockMvc, loginId, PASSWORD);
		long userId = userIdFromMe(mockMvc, session);
		createDiary(mockMvc, session, "rollback diary");
		long postId = createPost(mockMvc, session, "rollback post", "body");

		doThrow(new RuntimeException("simulated delete failure"))
				.when(userRepositorySpy)
				.delete(ArgumentMatchers.<User>any());

		CsrfWire csrf = fetchCsrf(mockMvc, session);
		assertThatThrownBy(() -> postWithdraw(mockMvc, session, csrf, withdrawBody(PASSWORD, true)).andReturn())
				.hasRootCauseMessage("simulated delete failure");

		assertThat(userRepository.findByLoginId(loginId)).isPresent();
		assertThat(diaryRepository.findByUser_IdOrderByCreatedAtDescIdDesc(userId)).isNotEmpty();
		assertThat(postRepository.findById(postId)).isPresent();
		verify(s3ObjectDeleteQueueService, never()).enqueueAllForDeleteAfterCommit(anyIterable());
		verify(applicationEventPublisher, never()).publishEvent(any(UserWithdrawnEvent.class));

		mockMvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
	}
}