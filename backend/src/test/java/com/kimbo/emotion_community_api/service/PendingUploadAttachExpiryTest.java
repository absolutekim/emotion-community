package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.dao.CommunityPostImageUploadRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.entity.CommunityPostImageUpload;
import com.kimbo.emotion_community_api.entity.User;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@SpringBootTest(properties = { "spring.session.store-type=none" })
@Transactional
class PendingUploadAttachExpiryTest {

	@Autowired
	private CommunityPostImageService communityPostImageService;

	@Autowired
	private CommunityPostImageUploadRepository uploadRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private S3Client s3Client;

	@MockitoBean
	private S3Presigner s3Presigner;

	@Test
	void attachRejectsExpiredUploadId() {
		User user = userRepository.save(new User("expiry_" + System.nanoTime(), passwordEncoder.encode("password12")));
		Instant expiredAt = Instant.now().minus(1, ChronoUnit.MINUTES);
		CommunityPostImageUpload upload = uploadRepository.save(new CommunityPostImageUpload(
				user,
				"community-posts/pending/" + user.getId() + "/expired",
				"image/png",
				128,
				expiredAt,
				expiredAt.plus(5, ChronoUnit.MINUTES)));

		assertThatThrownBy(
				() -> communityPostImageService.attachPendingUpload(user.getId(), upload.getId(), 1L))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(ex -> ((ResponseStatusException) ex).getReason())
				.isEqualTo("Upload has expired");
	}
}