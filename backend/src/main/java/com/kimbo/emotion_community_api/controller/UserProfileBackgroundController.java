package com.kimbo.emotion_community_api.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.kimbo.emotion_community_api.dto.UserProfileBackgroundAttachRequest;
import com.kimbo.emotion_community_api.dto.UserProfileBackgroundUploadRequest;
import com.kimbo.emotion_community_api.dto.UserProfileBackgroundUploadResponse;
import com.kimbo.emotion_community_api.dto.UserResponse;
import com.kimbo.emotion_community_api.security.AppUserDetails;
import com.kimbo.emotion_community_api.security.CsrfGuard;
import com.kimbo.emotion_community_api.service.AuthService;
import com.kimbo.emotion_community_api.service.UserProfileBackgroundService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth/profile/background")
public class UserProfileBackgroundController {

	private final UserProfileBackgroundService userProfileBackgroundService;
	private final AuthService authService;

	public UserProfileBackgroundController(
			UserProfileBackgroundService userProfileBackgroundService,
			AuthService authService) {
		this.userProfileBackgroundService = userProfileBackgroundService;
		this.authService = authService;
	}

	@PostMapping("/upload-requests")
	public ResponseEntity<UserProfileBackgroundUploadResponse> createUploadRequest(
			@Valid @RequestBody UserProfileBackgroundUploadRequest request,
			HttpServletRequest httpRequest) {
		CsrfGuard.requireMatchingHeader(httpRequest);
		long userId = currentUserId();
		var response = userProfileBackgroundService.createUploadRequest(
				userId, request.contentType(), request.contentLength());
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	@PostMapping("/attach")
	public UserResponse attach(
			@Valid @RequestBody UserProfileBackgroundAttachRequest request,
			HttpServletRequest httpRequest) {
		CsrfGuard.requireMatchingHeader(httpRequest);
		long userId = currentUserId();
		userProfileBackgroundService.attachPendingUpload(userId, request.uploadId());
		return authService.currentUser();
	}

	@DeleteMapping
	public UserResponse removeBackground(HttpServletRequest httpRequest) {
		CsrfGuard.requireMatchingHeader(httpRequest);
		long userId = currentUserId();
		userProfileBackgroundService.removeBackground(userId);
		return authService.currentUser();
	}

	@DeleteMapping("/uploads/{uploadId}")
	public ResponseEntity<Void> abandonUpload(
			@PathVariable long uploadId,
			HttpServletRequest httpRequest) {
		CsrfGuard.requireMatchingHeader(httpRequest);
		long userId = currentUserId();
		userProfileBackgroundService.abandonUpload(userId, uploadId);
		return ResponseEntity.noContent().build();
	}

	private long currentUserId() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()
				|| !(authentication.getPrincipal() instanceof AppUserDetails principal)) {
			throw new BadCredentialsException("Not authenticated");
		}
		return principal.getUser().getId();
	}
}