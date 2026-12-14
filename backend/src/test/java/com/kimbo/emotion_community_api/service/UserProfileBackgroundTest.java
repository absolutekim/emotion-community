package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.net.URI;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.dao.UserProfileAvatarUploadRepository;
import com.kimbo.emotion_community_api.dao.UserProfileBackgroundUploadRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.entity.UserProfileBackgroundUpload;

import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

@SpringBootTest
@Transactional
class UserProfileBackgroundTest {

	@Autowired
	private UserProfileBackgroundService userProfileBackgroundService;

	@Autowired
	private UserProfileAvatarService userProfileAvatarService;

	@Autowired
	private UserProfileBackgroundUploadRepository uploadRepository;

	@Autowired
	private UserProfileAvatarUploadRepository avatarUploadRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private S3Client s3Client;

	@MockitoBean
	private S3Presigner s3Presigner;

	private User userA;
	private User userB;

	@BeforeEach
	void setUp() throws Exception {
		reset(s3Client, s3Presigner);
		String suffix = Long.toString(System.nanoTime());
		userA = userRepository.save(new User("bg_user_a_" + suffix, passwordEncoder.encode("password12")));
		userB = userRepository.save(new User("bg_user_b_" + suffix, passwordEncoder.encode("password12")));

		PresignedPutObjectRequest putPresigned = mock(PresignedPutObjectRequest.class);
		when(putPresigned.url()).thenReturn(URI.create("https://example.com/upload").toURL());
		when(s3Presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(putPresigned);
		PresignedGetObjectRequest getPresigned = mock(PresignedGetObjectRequest.class);
		when(getPresigned.url()).thenReturn(URI.create("https://example.com/view").toURL());
		when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(getPresigned);
		clearInvocations(s3Client);
	}

	@Test
	void backgroundAttachRejectsAvatarUploadId() {
		long avUploadId = userProfileAvatarService
				.createUploadRequest(userA.getId(), "image/jpeg", 256)
				.uploadId();
		var avUpload = avatarUploadRepository.findById(avUploadId).orElseThrow();
		when(s3Client.headObject(any(HeadObjectRequest.class))).thenReturn(HeadObjectResponse.builder()
				.contentLength(avUpload.getDeclaredContentLength())
				.contentType(avUpload.getDeclaredContentType())
				.build());

		assertThatThrownBy(() -> userProfileBackgroundService.attachPendingUpload(userA.getId(), avUploadId))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
				.isEqualTo(400);
	}

	@Test
	void userBCannotAttachUserAUpload() {
		long uploadId = createMockedUpload(userA.getId(), "image/png", 128);
		mockSuccessfulHeadAndPng(uploadId);

		assertThatThrownBy(() -> userProfileBackgroundService.attachPendingUpload(userB.getId(), uploadId))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
				.isEqualTo(400);
	}

	@Test
	void attachSetsProfileKeyUnderBackgroundsPrefix() {
		long uploadId = createMockedUpload(userA.getId(), "image/jpeg", 256);
		mockSuccessfulHeadAndJpeg(uploadId);
		when(s3Client.copyObject(any(CopyObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.CopyObjectResponse.builder().build());
		when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.DeleteObjectResponse.builder().build());

		userProfileBackgroundService.attachPendingUpload(userA.getId(), uploadId);

		User refreshed = userRepository.findById(userA.getId()).orElseThrow();
		assertThat(refreshed.getProfileBackgroundObjectKey())
				.startsWith(UserProfileBackgroundService.KEY_PREFIX + "backgrounds/");
		assertThat(userProfileBackgroundService.presignViewUrl(refreshed.getProfileBackgroundObjectKey()))
				.isEqualTo("https://example.com/view");
	}

	@Test
	void attachReplacesBackgroundAndDeletesOldObject() {
		long firstUploadId = createMockedUpload(userA.getId(), "image/jpeg", 256);
		mockSuccessfulHeadAndJpeg(firstUploadId);
		when(s3Client.copyObject(any(CopyObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.CopyObjectResponse.builder().build());
		when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.DeleteObjectResponse.builder().build());

		userProfileBackgroundService.attachPendingUpload(userA.getId(), firstUploadId);
		String firstKey = userRepository.findById(userA.getId()).orElseThrow().getProfileBackgroundObjectKey();
		clearInvocations(s3Client);

		long secondUploadId = createMockedUpload(userA.getId(), "image/jpeg", 256);
		mockSuccessfulHeadAndJpeg(secondUploadId);
		when(s3Client.copyObject(any(CopyObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.CopyObjectResponse.builder().build());
		when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.DeleteObjectResponse.builder().build());

		userProfileBackgroundService.attachPendingUpload(userA.getId(), secondUploadId);

		String secondKey = userRepository.findById(userA.getId()).orElseThrow().getProfileBackgroundObjectKey();
		assertThat(secondKey).isNotEqualTo(firstKey);
		verify(s3Client, times(2)).deleteObject(any(DeleteObjectRequest.class));
		verify(s3Client).deleteObject(argThat((DeleteObjectRequest req) -> firstKey.equals(req.key())));
	}

	@Test
	void attachFailsWhenCopyFailsAndKeepsPendingUpload() {
		long uploadId = createMockedUpload(userA.getId(), "image/jpeg", 256);
		mockSuccessfulHeadAndJpeg(uploadId);
		when(s3Client.copyObject(any(CopyObjectRequest.class)))
				.thenThrow(S3Exception.builder().message("copy-fail").build());

		assertThatThrownBy(() -> userProfileBackgroundService.attachPendingUpload(userA.getId(), uploadId))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
				.isEqualTo(502);

		assertThat(uploadRepository.findById(uploadId)).isPresent();
		assertThat(uploadRepository.findById(uploadId).orElseThrow().getAttachedUserId()).isNull();
	}

	@Test
	void abandonRemovesPendingUpload() {
		long uploadId = createMockedUpload(userA.getId(), "image/png", 100);
		when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.DeleteObjectResponse.builder().build());

		userProfileBackgroundService.abandonUpload(userA.getId(), uploadId);
		verify(s3Client).deleteObject(any(DeleteObjectRequest.class));
		assertThat(uploadRepository.findById(uploadId)).isEmpty();
	}

	@Test
	void removeBackgroundClearsKey() {
		long uploadId = createMockedUpload(userA.getId(), "image/jpeg", 256);
		mockSuccessfulHeadAndJpeg(uploadId);
		when(s3Client.copyObject(any(CopyObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.CopyObjectResponse.builder().build());
		when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.DeleteObjectResponse.builder().build());

		userProfileBackgroundService.attachPendingUpload(userA.getId(), uploadId);
		userProfileBackgroundService.removeBackground(userA.getId());

		assertThat(userRepository.findById(userA.getId()).orElseThrow().getProfileBackgroundObjectKey()).isNull();
	}

	private long createMockedUpload(long userId, String contentType, long length) {
		return userProfileBackgroundService.createUploadRequest(userId, contentType, length).uploadId();
	}

	private void mockSuccessfulHeadAndPng(long uploadId) {
		UserProfileBackgroundUpload upload = uploadRepository.findById(uploadId).orElseThrow();
		when(s3Client.headObject(any(HeadObjectRequest.class))).thenReturn(HeadObjectResponse.builder()
				.contentLength(upload.getDeclaredContentLength())
				.contentType(upload.getDeclaredContentType())
				.build());
		byte[] pngMagic = new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A };
		when(s3Client.getObject(any(GetObjectRequest.class))).thenReturn(buildInputStream(pngMagic));
	}

	private void mockSuccessfulHeadAndJpeg(long uploadId) {
		UserProfileBackgroundUpload upload = uploadRepository.findById(uploadId).orElseThrow();
		when(s3Client.headObject(any(HeadObjectRequest.class))).thenReturn(HeadObjectResponse.builder()
				.contentLength(upload.getDeclaredContentLength())
				.contentType(upload.getDeclaredContentType())
				.build());
		byte[] jpegMagic = new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0, 0, 0 };
		when(s3Client.getObject(any(GetObjectRequest.class))).thenReturn(buildInputStream(jpegMagic));
	}

	private ResponseInputStream<software.amazon.awssdk.services.s3.model.GetObjectResponse> buildInputStream(byte[] bytes) {
		return new ResponseInputStream<>(
				software.amazon.awssdk.services.s3.model.GetObjectResponse.builder().build(),
				new ByteArrayInputStream(bytes));
	}
}