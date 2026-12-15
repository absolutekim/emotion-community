package com.kimbo.emotion_community_api.service;

import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.createDiary;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.createPost;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.fetchCsrf;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.postWithdraw;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.signupAndLogin;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.userIdFromMe;
import static com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.withdrawBody;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.kimbo.emotion_community_api.dao.CommunityPostRecommendRepository;
import com.kimbo.emotion_community_api.dao.CommunityReplyNotificationRepository;
import com.kimbo.emotion_community_api.dao.DiaryRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.AnalyzeEmotionResponse;
import com.kimbo.emotion_community_api.support.WithdrawRateLimiter;
import com.kimbo.emotion_community_api.support.WithdrawalIntegrationTestSupport.CsrfWire;

@SpringBootTest(properties = { "spring.session.store-type=none" })
@AutoConfigureMockMvc
class AuthWithdrawalPersonalDataMvcTest {

	private static final String PASSWORD = "password12";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private DiaryRepository diaryRepository;

	@Autowired
	private CommunityPostRecommendRepository recommendRepository;

	@Autowired
	private CommunityReplyNotificationRepository notificationRepository;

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
	void removesUserDiariesAndProfileFromMe() throws Exception {
		String loginId = "wd_data_" + System.nanoTime();
		MockHttpSession session = signupAndLogin(mockMvc, loginId, PASSWORD);
		long userId = userIdFromMe(mockMvc, session);
		createDiary(mockMvc, session, "private diary");
		assertThat(diaryRepository.findByUser_IdOrderByCreatedAtDescIdDesc(userId)).isNotEmpty();
		CsrfWire csrf = fetchCsrf(mockMvc, session);
		postWithdraw(mockMvc, session, csrf, withdrawBody(PASSWORD, true)).andExpect(status().isNoContent());
		assertThat(userRepository.findByLoginId(loginId)).isEmpty();
		assertThat(diaryRepository.findByUser_IdOrderByCreatedAtDescIdDesc(userId)).isEmpty();
		mockMvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
	}

	@Test
	void resignupSameLoginIdHasDifferentUserId() throws Exception {
		String loginId = "wd_reid_" + System.nanoTime();
		MockHttpSession session = signupAndLogin(mockMvc, loginId, PASSWORD);
		long oldUserId = userIdFromMe(mockMvc, session);
		createDiary(mockMvc, session, "old diary");
		createPost(mockMvc, session, "old post", "body");
		CsrfWire csrf = fetchCsrf(mockMvc, session);
		postWithdraw(mockMvc, session, csrf, withdrawBody(PASSWORD, true)).andExpect(status().isNoContent());
		MockHttpSession oldSession = session;
		mockMvc.perform(get("/api/auth/me").session(oldSession)).andExpect(status().isUnauthorized());
		MockHttpSession newSession = signupAndLogin(mockMvc, loginId, PASSWORD);
		long newUserId = userIdFromMe(mockMvc, newSession);
		assertThat(newUserId).isNotEqualTo(oldUserId);
		assertThat(diaryRepository.findByUser_IdOrderByCreatedAtDescIdDesc(newUserId)).isEmpty();
		mockMvc.perform(get("/api/auth/me").session(oldSession)).andExpect(status().isUnauthorized());
	}

	@Test
	void wrongPasswordDoesNotDeleteDiaries() throws Exception {
		String loginId = "wd_rollback_" + System.nanoTime();
		MockHttpSession session = signupAndLogin(mockMvc, loginId, PASSWORD);
		long userId = userIdFromMe(mockMvc, session);
		createDiary(mockMvc, session, "stay");
		CsrfWire csrf = fetchCsrf(mockMvc, session);
		postWithdraw(mockMvc, session, csrf, withdrawBody("badpass99", true)).andExpect(status().isBadRequest());
		assertThat(userRepository.findByLoginId(loginId)).isPresent();
		assertThat(diaryRepository.findByUser_IdOrderByCreatedAtDescIdDesc(userId)).hasSize(1);
		mockMvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
	}
}