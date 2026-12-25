package com.kimbo.emotion_community_api.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "community_post_image_uploads")
public class CommunityPostImageUpload {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Column(name = "object_key", nullable = false, length = 512, unique = true)
	private String objectKey;

	@Column(name = "declared_content_type", nullable = false, length = 64)
	private String declaredContentType;

	@Column(name = "declared_content_length", nullable = false)
	private long declaredContentLength;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "attached_post_id")
	private Long attachedPostId;

	@Column(name = "upload_expires_at", nullable = false)
	private Instant uploadExpiresAt;

	@Column(name = "object_purge_after", nullable = false)
	private Instant objectPurgeAfter;

	protected CommunityPostImageUpload() {
	}

	public CommunityPostImageUpload(
			User user,
			String objectKey,
			String declaredContentType,
			long declaredContentLength,
			Instant uploadExpiresAt,
			Instant objectPurgeAfter) {
		this(user, objectKey, declaredContentType, declaredContentLength, Instant.now(), uploadExpiresAt, objectPurgeAfter);
	}

	public CommunityPostImageUpload(
			User user,
			String objectKey,
			String declaredContentType,
			long declaredContentLength,
			Instant createdAt,
			Instant uploadExpiresAt,
			Instant objectPurgeAfter) {
		this.user = user;
		this.objectKey = objectKey;
		this.declaredContentType = declaredContentType;
		this.declaredContentLength = declaredContentLength;
		this.createdAt = createdAt;
		this.uploadExpiresAt = uploadExpiresAt;
		this.objectPurgeAfter = objectPurgeAfter;
	}

	public Long getId() {
		return id;
	}

	public User getUser() {
		return user;
	}

	public String getObjectKey() {
		return objectKey;
	}

	public String getDeclaredContentType() {
		return declaredContentType;
	}

	public long getDeclaredContentLength() {
		return declaredContentLength;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Long getAttachedPostId() {
		return attachedPostId;
	}

	public Instant getUploadExpiresAt() {
		return uploadExpiresAt;
	}

	public Instant getObjectPurgeAfter() {
		return objectPurgeAfter;
	}

	public boolean isPending() {
		return attachedPostId == null;
	}

	public void markAttached(long postId, String finalObjectKey, boolean replaceObjectKeyWithFinal) {
		this.attachedPostId = postId;
		if (replaceObjectKeyWithFinal) {
			this.objectKey = finalObjectKey;
		}
	}

	/** Post row removed but final S3 object may still need deletion (retry uses object_key). */
	public void markAwaitingPostImageS3Delete(String finalObjectKey) {
		this.attachedPostId = null;
		this.objectKey = finalObjectKey;
	}
}