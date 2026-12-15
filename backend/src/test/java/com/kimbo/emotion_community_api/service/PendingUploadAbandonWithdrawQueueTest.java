package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.dao.CommunityPostImageUploadRepository;
import com.kimbo.emotion_community_api.dao.S3PendingObjectDeleteRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.entity.User;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

@SpringBootTest(properties = { "spring.session.store-type=none" })
@Transactional
class PendingUploadAbandonWithdrawQueueTest {

	@Autowired
	private CommunityPostImageService communityPostImageService;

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

	@BeforeEach
	void setUp() throws Exception {
		PresignedPutObjectRequest putPresigned = Mockito.mock(PresignedPutObjectRequest.class);
		when(putPresigned.url()).thenReturn(java.net.URI.create("https://example.com/upload").toURL());
		when(s3Presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(putPresigned);
	}

	@Test
	void abandonRemovesRowButKeepsScheduledQueueKeyAfterCommit() {
		User user = userRepository.save(new User("abandon_q_" + System.nanoTime(), passwordEncoder.encode("password12")));
		long uploadId = communityPostImageService.createUploadRequest(user.getId(), "image/png", 100).uploadId();
		String pendingKey = uploadRepository.findById(uploadId).orElseThrow().getObjectKey();
		var purgeAfter = uploadRepository.findById(uploadId).orElseThrow().getObjectPurgeAfter();

		communityPostImageService.abandonUpload(user.getId(), uploadId);

		assertThat(uploadRepository.findById(uploadId)).isEmpty();

		TestTransaction.flagForCommit();
		TestTransaction.end();

		var queued = pendingDeleteRepository.findByObjectKey(pendingKey).orElseThrow();
		assertThat(queued.getNextAttemptAt().getEpochSecond()).isEqualTo(purgeAfter.getEpochSecond());

		TestTransaction.start();
	}
}