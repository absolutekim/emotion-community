package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.config.DiaryContentProperties;
import com.kimbo.emotion_community_api.dao.DiaryRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.UpdateDiaryRequest;
import com.kimbo.emotion_community_api.entity.Diary;
import com.kimbo.emotion_community_api.entity.User;

@SpringBootTest
@Transactional
@TestPropertySource(properties = "diary.content.max-chars=4000")
class DiaryLegacyContentLengthTest {

	@Autowired
	private DiaryService diaryService;

	@Autowired
	private DiaryRepository diaryRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private DiaryContentProperties diaryContentProperties;

	@MockitoBean
	private EmotionInferenceService emotionInferenceService;

	private User user;
	private long legacyDiaryId;
	private String legacyContent;

	@BeforeEach
	void setUp() {
		user = userRepository.save(new User("legacy_len_" + System.nanoTime(), passwordEncoder.encode("password12")));
		legacyContent = "L".repeat(diaryContentProperties.maxChars() + 50);
		Diary legacy = diaryRepository.save(new Diary(user, legacyContent, "중립"));
		legacyDiaryId = legacy.getId();
	}

	@Test
	void legacyOversizedDiaryRemainsReadable() {
		var listed = diaryService.listPageForUser(user.getId(), 20, null, null);

		assertThat(listed.items()).hasSize(1);
		assertThat(listed.items().get(0).content()).hasSize(legacyContent.length());
	}

	@Test
	void updateStillOversizedRejectsBeforeInference() {
		assertThatThrownBy(() -> diaryService.update(user.getId(), legacyDiaryId, new UpdateDiaryRequest(legacyContent)))
				.isInstanceOf(ResponseStatusException.class)
				.satisfies(ex -> {
					var status = ((ResponseStatusException) ex).getStatusCode();
					assertThat(status.value()).isEqualTo(HttpStatus.BAD_REQUEST.value());
					assertThat(((ResponseStatusException) ex).getReason()).contains("maximum length");
				});

		verify(emotionInferenceService, never()).analyze(anyString());
	}
}