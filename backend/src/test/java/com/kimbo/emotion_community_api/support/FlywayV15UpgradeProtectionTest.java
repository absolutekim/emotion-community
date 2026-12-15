package com.kimbo.emotion_community_api.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.dao.CommunityPostImageUploadRepository;
import com.kimbo.emotion_community_api.dao.S3PendingObjectDeleteRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.entity.CommunityPostImageUpload;
import com.kimbo.emotion_community_api.entity.S3PendingObjectDelete;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.service.CommunityPostImageService;
import com.kimbo.emotion_community_api.service.ExpiredPendingUploadCleanupService;

import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

/**
 * V15 backfill semantics on the migrated {@code emotion_community_test} schema (mock S3).
 */
@SpringBootTest(properties = { "spring.session.store-type=none" })
@Transactional
class FlywayV15UpgradeProtectionTest {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private CommunityPostImageUploadRepository uploadRepository;

	@Autowired
	private S3PendingObjectDeleteRepository pendingDeleteRepository;

	@Autowired
	private ExpiredPendingUploadCleanupService cleanupService;

	@Autowired
	private CommunityPostImageService communityPostImageService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private S3Client s3Client;

	@MockitoBean
	private S3Presigner s3Presigner;

	@BeforeEach
	void setUpMocks() throws Exception {
		PresignedPutObjectRequest putPresigned = Mockito.mock(PresignedPutObjectRequest.class);
		when(putPresigned.url()).thenReturn(java.net.URI.create("https://example.com/upload").toURL());
		when(s3Presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(putPresigned);
	}

	@Test
	void v15BackfillUsesCreatedAtPlusTenAndFifteenMinutes() {
		assertThat(flywayVersionApplied("15")).isTrue();

		User user = userRepository.save(new User("v15_" + System.nanoTime(), passwordEncoder.encode("password12")));
		var created = communityPostImageService.createUploadRequest(user.getId(), "image/png", 64);
		long uploadId = created.uploadId();

		Map<String, Object> row = jdbcTemplate.queryForMap(
				"""
				SELECT
				  TIMESTAMPDIFF(MINUTE, created_at, upload_expires_at) AS exp_minutes,
				  TIMESTAMPDIFF(MINUTE, created_at, object_purge_after) AS purge_minutes
				FROM community_post_image_uploads WHERE id = ?
				""",
				uploadId);

		assertThat(((Number) row.get("exp_minutes")).intValue()).isEqualTo(10);
		assertThat(((Number) row.get("purge_minutes")).intValue()).isEqualTo(15);
	}

	@Test
	void existingDeleteQueueRowHasNextAttemptAt() {
		String key = "community-posts/v15-queue/" + System.nanoTime();
		pendingDeleteRepository.save(new S3PendingObjectDelete(key));
		assertThat(pendingDeleteRepository.findByObjectKey(key).orElseThrow().getNextAttemptAt()).isNotNull();
	}

	@Test
	void attachedFinalKeyIsNotQueuedByExpiredCleanup() throws Exception {
		User user = userRepository.save(new User("v15_att_" + System.nanoTime(), passwordEncoder.encode("password12")));
		Instant purgeAfter = Instant.now().minus(1, ChronoUnit.MINUTES);
		String finalKey = "community-posts/posts/42/protected.jpg";
		CommunityPostImageUpload attached = new CommunityPostImageUpload(
				user,
				finalKey,
				"image/jpeg",
				128,
				purgeAfter.minus(10, ChronoUnit.MINUTES),
				purgeAfter);
		attached.markAttached(42L, finalKey, false);
		uploadRepository.save(attached);

		int removed = cleanupService.cleanupExpiredPendingUploads();

		assertThat(removed).isEqualTo(0);
		assertThat(uploadRepository.findByObjectKey(finalKey)).isPresent();
		assertThat(pendingDeleteRepository.findByObjectKey(finalKey)).isEmpty();
		verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
	}

	@Test
	void cleanupBeforeAttachRemovesRowAndRejectsAttach() {
		User user = userRepository.save(new User("v15_cln_" + System.nanoTime(), passwordEncoder.encode("password12")));
		Instant purgeAfter = Instant.now().minus(1, ChronoUnit.MINUTES);
		String pendingKey = "community-posts/pending/" + user.getId() + "/cleanup-first";
		CommunityPostImageUpload upload = uploadRepository.save(new CommunityPostImageUpload(
				user,
				pendingKey,
				"image/png",
				64,
				purgeAfter.minus(5, ChronoUnit.MINUTES),
				purgeAfter));

		int removed = cleanupService.cleanupExpiredPendingUploads();
		assertThat(removed).isEqualTo(1);
		assertThat(pendingDeleteRepository.findByObjectKey(pendingKey)).isPresent();

		assertThatThrownBy(
				() -> communityPostImageService.attachPendingUpload(user.getId(), upload.getId(), 99L))
				.isInstanceOf(ResponseStatusException.class);
	}

	@Test
	void attachBeforeCleanupPreservesRowAndSkipsPurge() {
		User user = userRepository.save(new User("v15_reg_" + System.nanoTime(), passwordEncoder.encode("password12")));
		Instant purgeAfter = Instant.now().minus(1, ChronoUnit.MINUTES);
		Instant expiresAt = Instant.now().plus(5, ChronoUnit.MINUTES);
		String pendingKey = "community-posts/pending/" + user.getId() + "/attach-first";
		CommunityPostImageUpload upload = uploadRepository.save(new CommunityPostImageUpload(
				user,
				pendingKey,
				"image/jpeg",
				256,
				expiresAt,
				purgeAfter));

		mockSuccessfulHeadAndJpeg();
		when(s3Client.copyObject(any(CopyObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.CopyObjectResponse.builder().build());
		when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.DeleteObjectResponse.builder().build());

		String finalKey = communityPostImageService.attachPendingUpload(user.getId(), upload.getId(), 101L);
		assertThat(finalKey).contains("/posts/101/");

		int removed = cleanupService.cleanupExpiredPendingUploads();
		assertThat(removed).isEqualTo(0);
		assertThat(pendingDeleteRepository.findByObjectKey(pendingKey)).isEmpty();
		assertThat(uploadRepository.findById(upload.getId())).isPresent();
	}

	private void mockSuccessfulHeadAndJpeg() {
		when(s3Client.headObject(any(HeadObjectRequest.class)))
				.thenReturn(HeadObjectResponse.builder().contentLength(256L).contentType("image/jpeg").build());
		byte[] jpegMagic = new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0, 0, 0 };
		when(s3Client.getObject(any(GetObjectRequest.class))).thenReturn(buildInputStream(jpegMagic));
	}

	private ResponseInputStream<software.amazon.awssdk.services.s3.model.GetObjectResponse> buildInputStream(
			byte[] bytes) {
		return new ResponseInputStream<>(
				software.amazon.awssdk.services.s3.model.GetObjectResponse.builder().build(),
				new ByteArrayInputStream(bytes));
	}

	private boolean flywayVersionApplied(String version) {
		Integer count = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM flyway_schema_history WHERE version = ? AND success = 1",
				Integer.class,
				version);
		return count != null && count > 0;
	}
}