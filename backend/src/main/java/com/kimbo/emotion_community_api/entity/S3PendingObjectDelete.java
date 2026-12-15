package com.kimbo.emotion_community_api.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "s3_pending_object_deletes")
public class S3PendingObjectDelete {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "object_key", nullable = false, length = 512, unique = true)
	private String objectKey;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt = Instant.now();

	@Column(name = "attempt_count", nullable = false)
	private int attemptCount = 0;

	@Column(name = "last_error", length = 512)
	private String lastError;

	protected S3PendingObjectDelete() {
	}

	public S3PendingObjectDelete(String objectKey) {
		this.objectKey = objectKey;
	}

	public Long getId() {
		return id;
	}

	public String getObjectKey() {
		return objectKey;
	}

	public int getAttemptCount() {
		return attemptCount;
	}

	public String getLastError() {
		return lastError;
	}

	public void recordFailedAttempt(String message) {
		this.attemptCount += 1;
		this.lastError = message == null ? null : message.substring(0, Math.min(message.length(), 512));
	}
}