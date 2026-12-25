package com.kimbo.emotion_community_api.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.config.CommunityPostImageProperties;
import com.kimbo.emotion_community_api.config.PendingUploadMaintenanceProperties;
import com.kimbo.emotion_community_api.support.PendingUploadSchedule;
import com.kimbo.emotion_community_api.support.PendingUploadSupport;
import com.kimbo.emotion_community_api.dao.CommunityPostImageUploadRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.CommunityPostImageUploadResponse;
import com.kimbo.emotion_community_api.entity.CommunityPostImageUpload;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.CommunityPostImagePolicy;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

@Service
public class CommunityPostImageService {

	private static final Logger log = LoggerFactory.getLogger(CommunityPostImageService.class);

	private final CommunityPostImageProperties properties;
	private final PendingUploadMaintenanceProperties maintenanceProperties;
	private final CommunityPostImageUploadRepository uploadRepository;
	private final UserRepository userRepository;
	private final S3ObjectDeleteQueueService s3ObjectDeleteQueueService;
	private final S3Client s3Client;
	private final S3Presigner s3Presigner;
	private final Clock clock;

	public CommunityPostImageService(
			CommunityPostImageProperties properties,
			PendingUploadMaintenanceProperties maintenanceProperties,
			CommunityPostImageUploadRepository uploadRepository,
			UserRepository userRepository,
			S3ObjectDeleteQueueService s3ObjectDeleteQueueService,
			S3Client s3Client,
			S3Presigner s3Presigner,
			Clock clock) {
		this.properties = properties;
		this.maintenanceProperties = maintenanceProperties;
		this.uploadRepository = uploadRepository;
		this.userRepository = userRepository;
		this.s3ObjectDeleteQueueService = s3ObjectDeleteQueueService;
		this.s3Client = s3Client;
		this.s3Presigner = s3Presigner;
		this.clock = clock;
	}

	@Transactional
	public CommunityPostImageUploadResponse createUploadRequest(
			long userId,
			String contentType,
			long contentLength) {
		if (!CommunityPostImagePolicy.isAllowedContentType(contentType)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only JPEG and PNG images are allowed");
		}
		if (contentLength <= 0 || contentLength > properties.maxBytes()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image must be at most 5MB");
		}

		User user = userRepository.findById(userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

		String pendingKey = pendingObjectKey(userId);
		Instant createdAt = clock.instant();
		Instant uploadExpiresAt = PendingUploadSchedule.uploadExpiresAt(createdAt, properties);
		Instant objectPurgeAfter = PendingUploadSchedule.objectPurgeAfter(uploadExpiresAt, maintenanceProperties);
		CommunityPostImageUpload saved = uploadRepository.save(
				new CommunityPostImageUpload(
						user,
						pendingKey,
						contentType.trim(),
						contentLength,
						createdAt,
						uploadExpiresAt,
						objectPurgeAfter));

		String uploadUrl = presignPut(pendingKey, contentType, contentLength);
		return new CommunityPostImageUploadResponse(saved.getId(), uploadUrl);
	}

	@Transactional
	public String attachPendingUpload(long userId, long uploadId, long postId) {
		CommunityPostImageUpload upload = uploadRepository
				.findByIdAndUser_IdAndAttachedPostIdIsNull(uploadId, userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image upload"));
		PendingUploadSupport.assertAttachAllowed(upload.getUploadExpiresAt(), clock);

		HeadObjectResponse head = headOrBadRequest(upload.getObjectKey());
		validateHeadAgainstUpload(upload, head);
		validateMagicBytes(upload.getDeclaredContentType(), upload.getObjectKey());

		String extension = CommunityPostImagePolicy.fileExtensionForContentType(upload.getDeclaredContentType());
		String finalKey = properties.keyPrefix() + "posts/" + postId + "/" + UUID.randomUUID() + "." + extension;

		String pendingKey = upload.getObjectKey();
		copyObject(pendingKey, finalKey, upload.getDeclaredContentType());
		boolean pendingRemoved = deletePendingAfterAttach(pendingKey);

		upload.markAttached(postId, finalKey, pendingRemoved);
		return finalKey;
	}

	@Transactional
	public void abandonUpload(long userId, long uploadId) {
		CommunityPostImageUpload upload = uploadRepository
				.findByIdAndUser_IdAndAttachedPostIdIsNull(uploadId, userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		s3ObjectDeleteQueueService.enqueueScheduledPurgeAfterCommit(
				upload.getObjectKey(),
				upload.getObjectPurgeAfter());
		uploadRepository.delete(upload);
	}

	public void deletePostImage(String objectKey) {
		if (objectKey == null || objectKey.isBlank()) {
			return;
		}
		deleteObjectRequired(objectKey, "delete-post-image");
	}

	@Transactional
	public void retainPostImageDeleteTarget(long postId, String finalImageKey) {
		if (finalImageKey == null || finalImageKey.isBlank()) {
			return;
		}
		uploadRepository.findByAttachedPostId(postId).ifPresent(upload -> {
			upload.markAwaitingPostImageS3Delete(finalImageKey);
			uploadRepository.save(upload);
		});
	}

	public void completePostImageS3Deletion(String objectKey) {
		if (objectKey == null || objectKey.isBlank()) {
			return;
		}
		try {
			deleteObjectRequired(objectKey, "delete-post-image");
			uploadRepository.findByObjectKey(objectKey).ifPresent(uploadRepository::delete);
		}
		catch (ResponseStatusException ex) {
			log.warn("S3 post image delete after commit failed; key={}", objectKey);
		}
	}

	/**
	 * Manual recovery: retries S3 deletion for upload rows left after post DB delete ({@code /posts/} keys, detached).
	 */
	@Transactional
	public int retryOrphanedPostImageDeletions() {
		String postsMarker = "/posts/";
		int removed = 0;
		for (CommunityPostImageUpload upload : uploadRepository.findByAttachedPostIdIsNullAndObjectKeyContaining(postsMarker)) {
			String key = upload.getObjectKey();
			if (key == null || !key.contains(postsMarker)) {
				continue;
			}
			try {
				deleteObjectRequired(key, "retry-orphan-post-image");
				uploadRepository.delete(upload);
				removed++;
			}
			catch (ResponseStatusException ex) {
				log.warn("Orphaned post image S3 delete retry failed; key={}", key);
			}
		}
		return removed;
	}

	public String presignViewUrl(String objectKey) {
		if (objectKey == null || objectKey.isBlank()) {
			return null;
		}
		GetObjectRequest getRequest = GetObjectRequest.builder()
				.bucket(properties.bucket())
				.key(objectKey)
				.build();
		GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
				.getObjectRequest(getRequest)
				.signatureDuration(properties.presignGetDuration())
				.build();
		return s3Presigner.presignGetObject(presignRequest).url().toString();
	}

	private String pendingObjectKey(long userId) {
		return properties.keyPrefix() + "pending/" + userId + "/" + UUID.randomUUID();
	}

	private String presignPut(String objectKey, String contentType, long contentLength) {
		PutObjectRequest putObjectRequest = PutObjectRequest.builder()
				.bucket(properties.bucket())
				.key(objectKey)
				.contentType(contentType)
				.contentLength(contentLength)
				.build();
		PutObjectPresignRequest presignRequest = PutObjectPresignRequest.builder()
				.putObjectRequest(putObjectRequest)
				.signatureDuration(properties.presignPutDuration())
				.build();
		return s3Presigner.presignPutObject(presignRequest).url().toString();
	}

	private HeadObjectResponse headOrBadRequest(String objectKey) {
		try {
			return s3Client.headObject(HeadObjectRequest.builder()
					.bucket(properties.bucket())
					.key(objectKey)
					.build());
		} catch (NoSuchKeyException ex) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image has not been uploaded yet");
		} catch (S3Exception ex) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not verify uploaded image");
		}
	}

	private void validateHeadAgainstUpload(CommunityPostImageUpload upload, HeadObjectResponse head) {
		long actualSize = head.contentLength() == null ? 0L : head.contentLength();
		if (actualSize <= 0 || actualSize > properties.maxBytes()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image must be at most 5MB");
		}
		if (actualSize != upload.getDeclaredContentLength()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded image size does not match request");
		}

		String actualType = head.contentType() == null ? "" : head.contentType().toLowerCase();
		String declaredType = upload.getDeclaredContentType().toLowerCase();
		if (!actualType.equals(declaredType)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded image type does not match request");
		}
		if (!CommunityPostImagePolicy.isAllowedContentType(actualType)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only JPEG and PNG images are allowed");
		}
	}

	private void validateMagicBytes(String contentType, String objectKey) {
		byte[] firstBytes;
		try (var stream = s3Client.getObject(GetObjectRequest.builder()
				.bucket(properties.bucket())
				.key(objectKey)
				.range("bytes=0-7")
				.build())) {
			firstBytes = stream.readAllBytes();
		} catch (Exception ex) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read uploaded image");
		}
		if (!CommunityPostImagePolicy.matchesMagicBytes(contentType, firstBytes)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image file format is invalid");
		}
	}

	private void copyObject(String sourceKey, String destKey, String contentType) {
		try {
			s3Client.copyObject(CopyObjectRequest.builder()
					.sourceBucket(properties.bucket())
					.sourceKey(sourceKey)
					.destinationBucket(properties.bucket())
					.destinationKey(destKey)
					.contentType(contentType)
					.metadataDirective(software.amazon.awssdk.services.s3.model.MetadataDirective.REPLACE)
					.build());
		} catch (S3Exception ex) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not finalize uploaded image");
		}
	}

	private boolean deletePendingAfterAttach(String pendingKey) {
		try {
			s3Client.deleteObject(DeleteObjectRequest.builder()
					.bucket(properties.bucket())
					.key(pendingKey)
					.build());
			return true;
		} catch (S3Exception ex) {
			log.warn("S3 pending object delete failed after attach; key={}", pendingKey);
			return false;
		}
	}

	private void deleteObjectRequired(String objectKey, String context) {
		try {
			s3Client.deleteObject(DeleteObjectRequest.builder()
					.bucket(properties.bucket())
					.key(objectKey)
					.build());
		} catch (S3Exception ex) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not delete image from storage");
		}
	}
}