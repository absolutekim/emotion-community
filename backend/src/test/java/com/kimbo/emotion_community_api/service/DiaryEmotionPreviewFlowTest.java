package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.config.EmotionPreviewProperties;
import com.kimbo.emotion_community_api.controller.EmotionController;
import com.kimbo.emotion_community_api.dao.DiaryRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.AnalyzeEmotionRequest;
import com.kimbo.emotion_community_api.dto.AnalyzeEmotionResponse;
import com.kimbo.emotion_community_api.dto.CreateDiaryRequest;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.exception.EmotionInferenceUnavailableException;
import com.kimbo.emotion_community_api.security.AppUserDetails;

@SpringBootTest
@Transactional
@TestPropertySource(properties = "emotion.preview.ttl=15m")
class DiaryEmotionPreviewFlowTest {

	@Autowired
	private EmotionController emotionController;

	@Autowired
	private DiaryService diaryService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private DiaryRepository diaryRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private EmotionPreviewProperties previewProperties;

	@MockitoBean
	private EmotionInferenceService emotionInferenceService;

	private User user;
	private MockHttpSession session;

	@BeforeEach
	void setUp() {
		user = userRepository.save(new User("preview_flow_" + UUID.randomUUID(), passwordEncoder.encode("password12")));
		session = new MockHttpSession();
		var authentication = new UsernamePasswordAuthenticationToken(new AppUserDetails(user), null,
				new AppUserDetails(user).getAuthorities());
		SecurityContextHolder.getContext().setAuthentication(authentication);
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	private static String virtualBody() {
		return "verify-flow-virtual-" + UUID.randomUUID();
	}

	private AnalyzeEmotionResponse preview(String content) {
		var request = new MockHttpServletRequest();
		request.setSession(session);
		return emotionController.analyze(new AnalyzeEmotionRequest(content), request);
	}

	@Test
	void previewThenSaveSameBodyCallsInferenceOnce() {
		String content = virtualBody();
		when(emotionInferenceService.analyze(content)).thenReturn(new AnalyzeEmotionResponse("행복"));

		AnalyzeEmotionResponse previewResult = preview(content);
		var saved = diaryService.create(user.getId(), new CreateDiaryRequest(content), session);

		assertThat(previewResult.emotion()).isEqualTo("행복");
		assertThat(saved.emotion()).isEqualTo(previewResult.emotion());
		verify(emotionInferenceService, times(1)).analyze(content);
	}

	@Test
	void saveWithoutPreviewCallsInferenceOnce() {
		String content = virtualBody();
		when(emotionInferenceService.analyze(content)).thenReturn(new AnalyzeEmotionResponse("슬픔"));

		var saved = diaryService.create(user.getId(), new CreateDiaryRequest(content), session);

		assertThat(saved.emotion()).isEqualTo("슬픔");
		verify(emotionInferenceService, times(1)).analyze(content);
	}

	@Test
	void changedBodyAfterPreviewRequiresSecondInference() {
		String first = virtualBody();
		String second = virtualBody();
		when(emotionInferenceService.analyze(first)).thenReturn(new AnalyzeEmotionResponse("행복"));
		when(emotionInferenceService.analyze(second)).thenReturn(new AnalyzeEmotionResponse("분노"));

		preview(first);
		var saved = diaryService.create(user.getId(), new CreateDiaryRequest(second), session);

		assertThat(saved.emotion()).isEqualTo("분노");
		verify(emotionInferenceService, times(1)).analyze(first);
		verify(emotionInferenceService, times(1)).analyze(second);
	}

	@Test
	void failedPreviewIsNotReusedOnSave() {
		String content = virtualBody();
		when(emotionInferenceService.analyze(content))
				.thenThrow(new EmotionInferenceUnavailableException())
				.thenReturn(new AnalyzeEmotionResponse("불안"));

		assertThatThrownBy(() -> preview(content)).isInstanceOf(EmotionInferenceUnavailableException.class);

		var saved = diaryService.create(user.getId(), new CreateDiaryRequest(content), session);
		assertThat(saved.emotion()).isEqualTo("불안");
		verify(emotionInferenceService, times(2)).analyze(content);
	}

	@Test
	void expiredPreviewRequiresNewInference() throws Exception {
		String content = virtualBody();
		when(emotionInferenceService.analyze(content)).thenReturn(new AnalyzeEmotionResponse("놀람"));

		preview(content);

		var entry = session.getAttribute(EmotionPreviewSessionCache.SESSION_ATTRIBUTE);
		assertThat(entry).isInstanceOf(EmotionPreviewSessionCache.Entry.class);
		var expired = new EmotionPreviewSessionCache.Entry(
				((EmotionPreviewSessionCache.Entry) entry).userId(),
				((EmotionPreviewSessionCache.Entry) entry).contentHash(),
				((EmotionPreviewSessionCache.Entry) entry).emotion(),
				java.time.Instant.now().minusSeconds(1));
		session.setAttribute(EmotionPreviewSessionCache.SESSION_ATTRIBUTE, expired);

		var saved = diaryService.create(user.getId(), new CreateDiaryRequest(content), session);
		assertThat(saved.emotion()).isEqualTo("놀람");
		verify(emotionInferenceService, times(2)).analyze(content);
	}

	@Test
	void differentUserCannotReusePreviewCache() {
		User other = userRepository.save(new User("preview_flow_other_" + UUID.randomUUID(), passwordEncoder.encode("password12")));
		String content = virtualBody();
		when(emotionInferenceService.analyze(content)).thenReturn(new AnalyzeEmotionResponse("행복"));

		preview(content);
		var saved = diaryService.create(other.getId(), new CreateDiaryRequest(content), session);

		assertThat(saved.emotion()).isEqualTo("행복");
		verify(emotionInferenceService, times(2)).analyze(content);
	}

	@Test
	void failedSaveInferenceDoesNotCreateDiary() {
		String content = virtualBody();
		doThrowInferenceUnavailableOnSave(content);

		assertThatThrownBy(() -> diaryService.create(user.getId(), new CreateDiaryRequest(content), session))
				.isInstanceOf(EmotionInferenceUnavailableException.class);
		assertThat(diaryRepository.findByUser_IdOrderByCreatedAtDescIdDesc(user.getId())).isEmpty();
	}

	private void doThrowInferenceUnavailableOnSave(String content) {
		when(emotionInferenceService.analyze(content)).thenThrow(new EmotionInferenceUnavailableException());
	}

	@Test
	void previewTtlFromConfiguration() {
		assertThat(previewProperties.ttl()).isEqualTo(Duration.ofMinutes(15));
	}
}