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

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "community_post_comments")
public class CommunityPostComment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@OnDelete(action = OnDeleteAction.CASCADE)
	@JoinColumn(name = "post_id", nullable = false)
	private CommunityPost post;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_id")
	private User author;

	@Column(name = "author_withdrawn", nullable = false)
	private boolean authorWithdrawn = false;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String body;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "parent_id")
	private CommunityPostComment parent;

	@Column(nullable = false)
	private boolean deleted = false;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt = Instant.now();

	protected CommunityPostComment() {
	}

	public CommunityPostComment(CommunityPost post, User author, String body) {
		this(post, author, body, null);
	}

	public CommunityPostComment(
			CommunityPost post,
			User author,
			String body,
			CommunityPostComment parent) {
		this.post = post;
		this.author = author;
		this.body = body;
		this.parent = parent;
	}

	public Long getId() {
		return id;
	}

	public CommunityPost getPost() {
		return post;
	}

	public User getAuthor() {
		return author;
	}

	public String getBody() {
		return body;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void updateBody(String body) {
		this.body = body;
	}

	public CommunityPostComment getParent() {
		return parent;
	}

	public boolean isDeleted() {
		return deleted;
	}

	public void markDeleted() {
		this.deleted = true;
	}

	public boolean isAuthorWithdrawn() {
		return authorWithdrawn;
	}

	public void markAuthorWithdrawn(String body) {
		this.authorWithdrawn = true;
		this.author = null;
		this.body = body;
		this.deleted = false;
	}
}