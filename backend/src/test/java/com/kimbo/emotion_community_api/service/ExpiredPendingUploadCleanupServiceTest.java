package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.dao.CommunityPostImageUploadRepository;
import com.kimbo.emotion_community_api.dao.S3PendingObjectDeleteRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.entity.CommunityPostImageUpload;
import com.kimbo.emotion_community_api.entity.User;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectResponse;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

@SpringBootTest(properties = { "spring.session.store-type=none" })
@Transactional
class ExpiredPendingUploadCleanupServiceTest {

	private static final Instant FIXED_NOW = Instant.parse("2031-06-01T12:00:00Z");

	@TestConfiguration
	static class FixedClockConfig {

		@Bean
		@Primary
		Clock fixedClock() {
			return Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
		}
	}

	@Autowired
	private ExpiredPendingUploadCleanupService cleanupService;

	@Autowired
	private CommunityPostImageUploadRepository uploadRepository;

	@Autowired
	private S3PendingObjectDeleteRepository pendingDeleteRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private S3Client s3Client;

	@MockitoBean
	private S3Presigner s3Presigner;

	private User user;

	@BeforeEach
	void setUp() throws Exception {
		user = userRepository.save(new User("cleanup_" + System.nanoTime(), passwordEncoder.encode("password12")));
		PresignedPutObjectRequest putPresigned = org.mockito.Mockito.mock(PresignedPutObjectRequest.class);
		when(putPresigned.url()).thenReturn(java.net.URI.create("https://example.com/upload").toURL());
		when(s3Presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(putPresigned);
	}

	@Test
	void cleanupQueuesOnlyExpiredPendingRows() {
		Instant purgeAfter = FIXED_NOW.minus(1, ChronoUnit.MINUTES);
		Instant uploadExpires = purgeAfter.minus(5, ChronoUnit.MINUTES);
		String expiredKey = "community-posts/pending/" + user.getId() + "/expired";
		uploadRepository.save(new CommunityPostImageUpload(
				user, expiredKey, "image/png", 100, uploadExpires, purgeAfter));

		String activeKey = "community-posts/pending/" + user.getId() + "/active";
		uploadRepository.save(new CommunityPostImageUpload(
				user,
				activeKey,
				"image/png",
				100,
				FIXED_NOW.plus(5, ChronoUnit.MINUTES),
				FIXED_NOW.plus(15, ChronoUnit.MINUTES)));

		int removed = cleanupService.cleanupExpiredPendingUploads();

		assertThat(removed).isEqualTo(1);
		assertThat(uploadRepository.findByObjectKey(expiredKey)).isEmpty();
		assertThat(uploadRepository.findByObjectKey(activeKey)).isPresent();
		assertThat(pendingDeleteRepository.findByObjectKey(expiredKey)).isPresent();
		assertThat(pendingDeleteRepository.findByObjectKey(activeKey)).isEmpty();
		verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
	}

	@Test
	void cleanupSkipsAttachedFinalKeys() {
		Instant purgeAfter = FIXED_NOW.minus(1, ChronoUnit.MINUTES);
		String finalKey = "community-posts/posts/99/final.jpg";
		CommunityPostImageUpload attached = new CommunityPostImageUpload(
				user,
				finalKey,
				"image/jpeg",
				256,
				purgeAfter.minus(10, ChronoUnit.MINUTES),
				purgeAfter);
		attached.markAttached(99L, finalKey, false);
		uploadRepository.save(attached);

		int removed = cleanupService.cleanupExpiredPendingUploads();

		assertThat(removed).isEqualTo(0);
		assertThat(uploadRepository.findByObjectKey(finalKey)).isPresent();
	}
}