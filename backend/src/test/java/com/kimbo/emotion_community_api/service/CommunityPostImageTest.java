package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

import org.mockito.stubbing.Answer;

import java.io.ByteArrayInputStream;
import java.net.URI;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.dao.CommunityPostImageUploadRepository;
import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.CreateCommunityPostRequest;
import com.kimbo.emotion_community_api.entity.CommunityPostImageUpload;
import com.kimbo.emotion_community_api.entity.User;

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
class CommunityPostImageTest {

	@Autowired
	private CommunityPostService communityPostService;

	@Autowired
	private CommunityPostImageService communityPostImageService;

	@Autowired
	private CommunityPostImageUploadRepository uploadRepository;

	@MockitoSpyBean
	private CommunityPostRepository postRepository;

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
		reset(postRepository);
		String suffix = Long.toString(System.nanoTime());
		userA = userRepository.save(new User("image_user_a_" + suffix, passwordEncoder.encode("password12")));
		userB = userRepository.save(new User("image_user_b_" + suffix, passwordEncoder.encode("password12")));

		PresignedPutObjectRequest putPresigned = mock(PresignedPutObjectRequest.class);
		when(putPresigned.url()).thenReturn(URI.create("https://example.com/upload").toURL());
		when(s3Presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(putPresigned);
		PresignedGetObjectRequest getPresigned = mock(PresignedGetObjectRequest.class);
		when(getPresigned.url()).thenReturn(URI.create("https://example.com/view").toURL());
		when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(getPresigned);
		clearInvocations(s3Client);
	}

	@Test
	void createPostWithoutImageWorksAsBefore() {
		var created = communityPostService.create(userA.getId(), new CreateCommunityPostRequest("t", "b", null));
		assertThat(created.imageViewUrl()).isNull();
	}

	@Test
	void userBCannotAttachUserAUpload() {
		long uploadId = createMockedUpload(userA.getId(), "image/png", 128);
		mockSuccessfulHeadAndPng(uploadId);

		assertThatThrownBy(() -> communityPostService.create(
				userB.getId(),
				new CreateCommunityPostRequest("hacked", "body", uploadId)))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
				.isEqualTo(400);
	}

	@Test
	void createWithImageStoresKeyAndDeleteRemovesS3Object() {
		long uploadId = createMockedUpload(userA.getId(), "image/jpeg", 256);
		mockSuccessfulHeadAndJpeg(uploadId);
		when(s3Client.copyObject(any(CopyObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.CopyObjectResponse.builder().build());
		when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.DeleteObjectResponse.builder().build());

		var created = communityPostService.create(
				userA.getId(),
				new CreateCommunityPostRequest("photo", "caption", uploadId));

		assertThat(created.imageViewUrl()).isEqualTo("https://example.com/view");
		long postId = created.id();

		communityPostService.delete(userA.getId(), postId);
		assertThat(postRepository.findById(postId)).isEmpty();
	}

	@Test
	void attachFailsWhenCopyFailsAndKeepsPendingUpload() {
		long uploadId = createMockedUpload(userA.getId(), "image/jpeg", 256);
		mockSuccessfulHeadAndJpeg(uploadId);
		when(s3Client.copyObject(any(CopyObjectRequest.class)))
				.thenThrow(S3Exception.builder().message("copy-fail").build());

		assertThatThrownBy(() -> communityPostService.create(
				userA.getId(),
				new CreateCommunityPostRequest("photo", "caption", uploadId)))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
				.isEqualTo(502);

		assertThat(uploadRepository.findById(uploadId)).isPresent();
		assertThat(uploadRepository.findById(uploadId).orElseThrow().getAttachedPostId()).isNull();
	}

	@Test
	void abandonWhenS3DeleteFailsKeepsUploadRecord() {
		long uploadId = createMockedUpload(userA.getId(), "image/png", 100);
		when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
				.thenThrow(S3Exception.builder().message("delete-fail").build());

		assertThatThrownBy(() -> communityPostImageService.abandonUpload(userA.getId(), uploadId))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
				.isEqualTo(502);

		assertThat(uploadRepository.findById(uploadId)).isPresent();
	}

	@Test
	void deletePostRemovesDbRowBeforeS3AndAvoidsDanglingImageKeyOnRollback() {
		long uploadId = createMockedUpload(userA.getId(), "image/jpeg", 256);
		mockSuccessfulHeadAndJpeg(uploadId);
		when(s3Client.copyObject(any(CopyObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.CopyObjectResponse.builder().build());
		when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.DeleteObjectResponse.builder().build());

		var created = communityPostService.create(
				userA.getId(),
				new CreateCommunityPostRequest("photo", "caption", uploadId));
		long postId = created.id();
		assertThat(postRepository.findById(postId).orElseThrow().getImageObjectKey()).isNotBlank();

		communityPostService.delete(userA.getId(), postId);

		assertThat(postRepository.findById(postId)).isEmpty();
	}

	@Test
	void deletePostDoesNotInvokeS3WhenDbDeleteFails() {
		var created = communityPostService.create(
				userA.getId(),
				new CreateCommunityPostRequest("no image", "body", null));
		long postId = created.id();
		clearInvocations(s3Client);

		doThrow(new RuntimeException("db-delete-fail")).when(postRepository).delete(any());

		assertThatThrownBy(() -> communityPostService.delete(userA.getId(), postId))
				.isInstanceOf(RuntimeException.class);

		verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
		assertThat(postRepository.findById(postId)).isPresent();
	}

	@Test
	void postImageS3DeleteFailureRetainsUploadKeyAndRetryRemovesIt() {
		long uploadId = createMockedUpload(userA.getId(), "image/jpeg", 256);
		mockSuccessfulHeadAndJpeg(uploadId);
		when(s3Client.copyObject(any(CopyObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.CopyObjectResponse.builder().build());
		AtomicBoolean failPostImageDeleteOnce = new AtomicBoolean(true);
		Answer<?> deleteAnswer = invocation -> {
			DeleteObjectRequest request = invocation.getArgument(0);
			if (request.key().contains("/posts/") && failPostImageDeleteOnce.getAndSet(false)) {
				throw S3Exception.builder().message("final-delete-fail").build();
			}
			return software.amazon.awssdk.services.s3.model.DeleteObjectResponse.builder().build();
		};
		when(s3Client.deleteObject(any(DeleteObjectRequest.class))).thenAnswer(deleteAnswer);

		var created = communityPostService.create(
				userA.getId(),
				new CreateCommunityPostRequest("photo", "caption", uploadId));
		long postId = created.id();
		String finalKey = postRepository.findById(postId).orElseThrow().getImageObjectKey();

		communityPostService.delete(userA.getId(), postId);

		TestTransaction.flagForCommit();
		TestTransaction.end();

		assertThat(postRepository.findById(postId)).isEmpty();
		CommunityPostImageUpload retained = uploadRepository.findById(uploadId).orElseThrow();
		assertThat(retained.getObjectKey()).isEqualTo(finalKey);
		assertThat(retained.getAttachedPostId()).isNull();

		TestTransaction.start();
		List<Long> orphanUploadIdsBefore = uploadRepository
				.findByAttachedPostIdIsNullAndObjectKeyContaining("/posts/")
				.stream()
				.map(CommunityPostImageUpload::getId)
				.collect(Collectors.toList());
		assertThat(orphanUploadIdsBefore).contains(uploadId);

		int removed = communityPostImageService.retryOrphanedPostImageDeletions();
		assertThat(removed).isGreaterThanOrEqualTo(1);
		assertThat(removed).isLessThanOrEqualTo(orphanUploadIdsBefore.size());
		assertThat(uploadRepository.findById(uploadId)).isEmpty();

		TestTransaction.flagForRollback();
		TestTransaction.end();

		verify(s3Client, atLeastOnce()).deleteObject(any(DeleteObjectRequest.class));
		assertThat(uploadRepository.findById(uploadId)).isPresent();
	}

	@Test
	void attachWhenPendingDeleteFailsKeepsPendingObjectKeyForCleanup() {
		long uploadId = createMockedUpload(userA.getId(), "image/jpeg", 256);
		mockSuccessfulHeadAndJpeg(uploadId);
		when(s3Client.copyObject(any(CopyObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.CopyObjectResponse.builder().build());
		when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
				.thenThrow(S3Exception.builder().message("pending-delete-fail").build());

		var created = communityPostService.create(
				userA.getId(),
				new CreateCommunityPostRequest("photo", "caption", uploadId));

		CommunityPostImageUpload upload = uploadRepository.findById(uploadId).orElseThrow();
		assertThat(upload.getAttachedPostId()).isEqualTo(created.id());
		assertThat(upload.getObjectKey()).contains("/pending/");
		assertThat(created.imageViewUrl()).isNotNull();
	}

	@Test
	void abandonRemovesPendingUpload() {
		long uploadId = createMockedUpload(userA.getId(), "image/png", 100);
		when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
				.thenReturn(software.amazon.awssdk.services.s3.model.DeleteObjectResponse.builder().build());

		communityPostImageService.abandonUpload(userA.getId(), uploadId);
		verify(s3Client).deleteObject(any(DeleteObjectRequest.class));
		assertThat(uploadRepository.findById(uploadId)).isEmpty();
	}

	private long createMockedUpload(long userId, String contentType, long length) {
		var response = communityPostImageService.createUploadRequest(userId, contentType, length);
		return response.uploadId();
	}

	private void mockSuccessfulHeadAndPng(long uploadId) {
		CommunityPostImageUpload upload = uploadRepository.findById(uploadId).orElseThrow();
		when(s3Client.headObject(any(HeadObjectRequest.class))).thenReturn(HeadObjectResponse.builder()
				.contentLength(upload.getDeclaredContentLength())
				.contentType(upload.getDeclaredContentType())
				.build());
		byte[] pngMagic = new byte[] { (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A };
		when(s3Client.getObject(any(GetObjectRequest.class))).thenReturn(buildInputStream(pngMagic));
	}

	private void mockSuccessfulHeadAndJpeg(long uploadId) {
		CommunityPostImageUpload upload = uploadRepository.findById(uploadId).orElseThrow();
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