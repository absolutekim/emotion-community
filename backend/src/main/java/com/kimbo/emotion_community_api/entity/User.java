package com.kimbo.emotion_community_api.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "login_id", nullable = false, unique = true, length = 64)
	private String loginId;

	@Column(name = "password_hash", nullable = false, length = 255)
	private String passwordHash;

	@Column(name = "nickname", length = 20)
	private String nickname;

	@Column(name = "today_emotion_public", nullable = false)
	private boolean todayEmotionPublic = false;

	@Column(name = "profile_avatar_object_key", length = 512)
	private String profileAvatarObjectKey;

	@Column(name = "profile_background_object_key", length = 512)
	private String profileBackgroundObjectKey;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt = Instant.now();

	@Column(name = "credentials_version", nullable = false)
	private long credentialsVersion = 0L;

	protected User() {
	}

	public User(String loginId, String passwordHash) {
		this.loginId = loginId;
		this.passwordHash = passwordHash;
	}

	public Long getId() {
		return id;
	}

	public String getLoginId() {
		return loginId;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public String getNickname() {
		return nickname;
	}

	public void setNickname(String nickname) {
		this.nickname = nickname;
	}

	public boolean isTodayEmotionPublic() {
		return todayEmotionPublic;
	}

	public void setTodayEmotionPublic(boolean todayEmotionPublic) {
		this.todayEmotionPublic = todayEmotionPublic;
	}

	public String getProfileAvatarObjectKey() {
		return profileAvatarObjectKey;
	}

	public void setProfileAvatarObjectKey(String profileAvatarObjectKey) {
		this.profileAvatarObjectKey = profileAvatarObjectKey;
	}

	public String getProfileBackgroundObjectKey() {
		return profileBackgroundObjectKey;
	}

	public void setProfileBackgroundObjectKey(String profileBackgroundObjectKey) {
		this.profileBackgroundObjectKey = profileBackgroundObjectKey;
	}

	public long getCredentialsVersion() {
		return credentialsVersion;
	}

	public void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	public void bumpCredentialsVersion() {
		this.credentialsVersion += 1L;
	}

	/** Detached user for authenticated session principal (not managed by JPA). */
	public static User fromSessionSnapshot(long id, String loginId, String passwordHash, String nickname) {
		User user = new User(loginId, passwordHash);
		user.id = id;
		user.nickname = nickname;
		return user;
	}
}