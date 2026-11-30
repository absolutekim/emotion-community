package com.kimbo.emotion_community_api.security;

import java.io.Serializable;
import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.kimbo.emotion_community_api.entity.User;

public class AppUserDetails implements UserDetails, Serializable {

	private static final long serialVersionUID = 1L;

	private final long userId;
	private final String loginId;
	private final String nickname;
	private final transient String passwordHash;

	public AppUserDetails(User user) {
		this.userId = user.getId();
		this.loginId = user.getLoginId();
		this.nickname = user.getNickname();
		this.passwordHash = user.getPasswordHash();
	}

	public User getUser() {
		return User.fromSessionSnapshot(userId, loginId, "", nickname);
	}

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return List.of(new SimpleGrantedAuthority("ROLE_USER"));
	}

	@Override
	public String getPassword() {
		return passwordHash != null ? passwordHash : "";
	}

	@Override
	public String getUsername() {
		return loginId;
	}
}