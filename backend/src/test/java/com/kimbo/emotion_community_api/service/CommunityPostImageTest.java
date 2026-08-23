package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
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

	@Autowired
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
		userA = userRepository.save(new User("image_user_a", passwordEncoder.encode("password12")));
		userB = userRepository.save(new User("image_user_b", passwordEncoder.encode("password12")));

		PresignedPutObjectRequest putPresigned = mock(PresignedPutObjectRequest.class);
		when(putPresigned.url()).thenReturn(URI.create("https://example.com/upload").toURL());
		when(s3Presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(putPresigned);
		PresignedGetObjectRequest getPresigned = mock(PresignedGetObjectRequest.class);
		when(getPresigned.url()).thenReturn(URI.create("https://example.com/view").toURL());
		when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(getPresigned);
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
		verify(s3Client, atLeastOnce()).deleteObject(any(DeleteObjectRequest.class));
		assertThat(postRepository.findById(postId)).isEmpty();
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