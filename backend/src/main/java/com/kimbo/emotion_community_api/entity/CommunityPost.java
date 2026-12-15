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
@Table(name = "community_posts")
public class CommunityPost {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_id")
	private User author;

	@Column(name = "author_withdrawn", nullable = false)
	private boolean authorWithdrawn = false;

	@Column(nullable = false, length = 200)
	private String title;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String body;

	@Column(name = "image_object_key", length = 512)
	private String imageObjectKey;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt = Instant.now();

	protected CommunityPost() {
	}

	public CommunityPost(User author, String title, String body) {
		this.author = author;
		this.title = title;
		this.body = body;
	}

	public Long getId() {
		return id;
	}

	public User getAuthor() {
		return author;
	}

	public String getTitle() {
		return title;
	}

	public String getBody() {
		return body;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void updateTitleAndBody(String title, String body) {
		this.title = title;
		this.body = body;
	}

	public String getImageObjectKey() {
		return imageObjectKey;
	}

	public void setImageObjectKey(String imageObjectKey) {
		this.imageObjectKey = imageObjectKey;
	}

	public boolean isAuthorWithdrawn() {
		return authorWithdrawn;
	}

	public void markAuthorWithdrawn(String title, String body) {
		this.authorWithdrawn = true;
		this.author = null;
		this.title = title;
		this.body = body;
		this.imageObjectKey = null;
	}
}