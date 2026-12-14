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
@Table(name = "user_profile_avatar_uploads")
public class UserProfileAvatarUpload {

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
	private Instant createdAt = Instant.now();

	@Column(name = "attached_user_id")
	private Long attachedUserId;

	protected UserProfileAvatarUpload() {
	}

	public UserProfileAvatarUpload(User user, String objectKey, String declaredContentType, long declaredContentLength) {
		this.user = user;
		this.objectKey = objectKey;
		this.declaredContentType = declaredContentType;
		this.declaredContentLength = declaredContentLength;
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

	public Long getAttachedUserId() {
		return attachedUserId;
	}

	public boolean isPending() {
		return attachedUserId == null;
	}

	public void markAttached(long userId, String finalObjectKey, boolean replaceObjectKeyWithFinal) {
		this.attachedUserId = userId;
		if (replaceObjectKeyWithFinal) {
			this.objectKey = finalObjectKey;
		}
	}
}