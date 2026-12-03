package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.config.DiaryContentProperties;
import com.kimbo.emotion_community_api.controller.EmotionController;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.AnalyzeEmotionRequest;
import com.kimbo.emotion_community_api.dto.AnalyzeEmotionResponse;
import com.kimbo.emotion_community_api.dto.CreateDiaryRequest;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.exception.GuestAnalyzeRateLimitedException;
import com.kimbo.emotion_community_api.security.AppUserDetails;
import com.kimbo.emotion_community_api.support.GuestEmotionAnalyzeRateLimiter;

@SpringBootTest
@Transactional
@TestPropertySource(properties = {
		"diary.content.max-chars=20",
		"emotion.guest-analyze.rate-limit.per-minute=2",
		"emotion.guest-analyze.rate-limit.window=60s",
})
class GuestEmotionAnalyzeLimitsTest {

	@Autowired
	private EmotionController emotionController;

	@Autowired
	private DiaryService diaryService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private DiaryContentProperties diaryContentProperties;

	@Autowired
	private GuestEmotionAnalyzeRateLimiter rateLimiter;

	@MockitoBean
	private EmotionInferenceService emotionInferenceService;

	private User user;
	private MockHttpSession session;

	@BeforeEach
	void setUp() {
		rateLimiter.reset();
		user = userRepository.save(new User("guest_limit_" + UUID.randomUUID(), passwordEncoder.encode("password12")));
		session = new MockHttpSession();
		SecurityContextHolder.clearContext();
		when(emotionInferenceService.analyze(anyString())).thenReturn(new AnalyzeEmotionResponse("중립"));
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	private MockHttpServletRequest guestRequest(String remoteAddr) {
		var request = new MockHttpServletRequest();
		request.setRemoteAddr(remoteAddr);
		return request;
	}

	@Test
	void rejectsContentOverMaxLengthBeforeInference() {
		String body = "x".repeat(diaryContentProperties.maxChars() + 1);

		assertThatThrownBy(() -> emotionController.analyze(new AnalyzeEmotionRequest(body), guestRequest("1.2.3.4")))
				.isInstanceOf(ResponseStatusException.class)
				.satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));

		verify(emotionInferenceService, never()).analyze(anyString());
	}

	@Test
	void allowsContentAtMaxLengthBoundary() {
		String body = "a".repeat(diaryContentProperties.maxChars());

		var response = emotionController.analyze(new AnalyzeEmotionRequest(body), guestRequest("1.2.3.4"));

		assertThat(response.emotion()).isEqualTo("중립");
		verify(emotionInferenceService, times(1)).analyze(body);
	}

	@Test
	void guestRateLimitExceedsWithoutCallingInference() {
		var request = guestRequest("203.0.113.10");
		emotionController.analyze(new AnalyzeEmotionRequest("hello"), request);
		emotionController.analyze(new AnalyzeEmotionRequest("hello"), request);

		assertThatThrownBy(() -> emotionController.analyze(new AnalyzeEmotionRequest("hello"), request))
				.isInstanceOf(GuestAnalyzeRateLimitedException.class);

		verify(emotionInferenceService, times(2)).analyze("hello");
	}

	@Test
	void loggedInPreviewAndSaveFlowUnaffectedByGuestRateLimit() {
		var authentication = new UsernamePasswordAuthenticationToken(new AppUserDetails(user), null,
				new AppUserDetails(user).getAuthorities());
		SecurityContextHolder.getContext().setAuthentication(authentication);

		String content = "flow-" + UUID.randomUUID().toString().substring(0, 15);
		for (int i = 0; i < 5; i++) {
			var request = new MockHttpServletRequest();
			request.setSession(session);
			request.setRemoteAddr("203.0.113.99");
			emotionController.analyze(new AnalyzeEmotionRequest(content), request);
		}
		verify(emotionInferenceService, times(5)).analyze(content);

		var saved = diaryService.create(user.getId(), new CreateDiaryRequest(content), session);
		assertThat(saved.emotion()).isEqualTo("중립");
		verify(emotionInferenceService, times(5)).analyze(content);
	}
}