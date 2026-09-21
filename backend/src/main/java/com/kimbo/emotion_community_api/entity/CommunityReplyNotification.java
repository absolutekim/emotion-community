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
@Table(name = "community_reply_notifications")
public class CommunityReplyNotification {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "recipient_user_id", nullable = false)
	private User recipient;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "reply_comment_id")
	private CommunityPostComment replyComment;

	@Column(name = "post_id")
	private Long postId;

	@Column(name = "actor_display_name", nullable = false, length = 64)
	private String actorDisplayName;

	@Column(name = "post_title", nullable = false, length = 200)
	private String postTitle;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "read_at")
	private Instant readAt;

	protected CommunityReplyNotification() {
	}

	public CommunityReplyNotification(
			User recipient,
			CommunityPostComment replyComment,
			long postId,
			String actorDisplayName,
			String postTitle,
			Instant createdAt) {
		this.recipient = recipient;
		this.replyComment = replyComment;
		this.postId = postId;
		this.actorDisplayName = actorDisplayName;
		this.postTitle = postTitle;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public User getRecipient() {
		return recipient;
	}

	public CommunityPostComment getReplyComment() {
		return replyComment;
	}

	public Long getPostId() {
		return postId;
	}

	public String getActorDisplayName() {
		return actorDisplayName;
	}

	public String getPostTitle() {
		return postTitle;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getReadAt() {
		return readAt;
	}

	public boolean isRead() {
		return readAt != null;
	}

	public void markRead(Instant at) {
		if (readAt == null) {
			readAt = at;
		}
	}
}