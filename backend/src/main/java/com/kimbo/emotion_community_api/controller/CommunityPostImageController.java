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

import com.kimbo.emotion_community_api.dto.CommunityPostImageUploadRequest;
import com.kimbo.emotion_community_api.dto.CommunityPostImageUploadResponse;
import com.kimbo.emotion_community_api.security.AppUserDetails;
import com.kimbo.emotion_community_api.security.CsrfGuard;
import com.kimbo.emotion_community_api.service.CommunityPostImageService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/community/posts/images")
public class CommunityPostImageController {

	private final CommunityPostImageService communityPostImageService;

	public CommunityPostImageController(CommunityPostImageService communityPostImageService) {
		this.communityPostImageService = communityPostImageService;
	}

	@PostMapping("/upload-requests")
	public ResponseEntity<CommunityPostImageUploadResponse> createUploadRequest(
			@Valid @RequestBody CommunityPostImageUploadRequest request,
			HttpServletRequest httpRequest) {
		CsrfGuard.requireMatchingHeader(httpRequest);
		long userId = currentUserId();
		var response = communityPostImageService.createUploadRequest(
				userId, request.contentType(), request.contentLength());
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	@DeleteMapping("/{uploadId}")
	public ResponseEntity<Void> abandonUpload(
			@PathVariable long uploadId,
			HttpServletRequest httpRequest) {
		CsrfGuard.requireMatchingHeader(httpRequest);
		long userId = currentUserId();
		communityPostImageService.abandonUpload(userId, uploadId);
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