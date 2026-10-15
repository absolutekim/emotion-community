package com.kimbo.emotion_community_api.controller;

import java.time.Instant;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.kimbo.emotion_community_api.dto.CommunityPostListPageResponse;
import com.kimbo.emotion_community_api.dto.CommunityPostResponse;
import com.kimbo.emotion_community_api.dto.CreateCommunityPostRequest;
import com.kimbo.emotion_community_api.dto.UpdateCommunityPostRequest;
import com.kimbo.emotion_community_api.security.AppUserDetails;
import com.kimbo.emotion_community_api.security.CsrfGuard;
import com.kimbo.emotion_community_api.service.CommunityPostRecommendService;
import com.kimbo.emotion_community_api.service.CommunityPostService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/community/posts")
public class CommunityPostController {

	private final CommunityPostService communityPostService;
	private final CommunityPostRecommendService communityPostRecommendService;

	public CommunityPostController(
			CommunityPostService communityPostService,
			CommunityPostRecommendService communityPostRecommendService) {
		this.communityPostService = communityPostService;
		this.communityPostRecommendService = communityPostRecommendService;
	}

	@GetMapping
	public CommunityPostListPageResponse list(
			@RequestParam(defaultValue = "20") int limit,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant cursorCreatedAt,
			@RequestParam(required = false) Long cursorId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant newerCursorCreatedAt,
			@RequestParam(required = false) Long newerCursorId,
			@RequestParam(required = false) Long aroundPostId) {
		if (aroundPostId != null) {
			if (cursorCreatedAt != null || cursorId != null || newerCursorCreatedAt != null || newerCursorId != null) {
				throw new org.springframework.web.server.ResponseStatusException(
						HttpStatus.BAD_REQUEST, "aroundPostId cannot be combined with cursor");
			}
			return communityPostService.listPublicAround(optionalCurrentUserId().orElse(null), aroundPostId, limit);
		}
		if (newerCursorCreatedAt != null || newerCursorId != null) {
			if (cursorCreatedAt != null || cursorId != null) {
				throw new org.springframework.web.server.ResponseStatusException(
						HttpStatus.BAD_REQUEST, "Newer cursor cannot be combined with older cursor");
			}
			if ((newerCursorCreatedAt == null) != (newerCursorId == null)) {
				throw new org.springframework.web.server.ResponseStatusException(
						HttpStatus.BAD_REQUEST, "Newer cursor createdAt and id must be provided together");
			}
			return communityPostService.listPublicPageNewer(
					optionalCurrentUserId().orElse(null), limit, newerCursorCreatedAt, newerCursorId);
		}
		return communityPostService.listPublicPage(
				optionalCurrentUserId().orElse(null), limit, cursorCreatedAt, cursorId);
	}

	@PostMapping
	public ResponseEntity<CommunityPostResponse> create(
			@Valid @RequestBody CreateCommunityPostRequest request,
			HttpServletRequest httpRequest) {
		CsrfGuard.requireMatchingHeader(httpRequest);
		long userId = currentUserId();
		return ResponseEntity.status(HttpStatus.CREATED).body(communityPostService.create(userId, request));
	}

	@PutMapping("/{id}")
	public CommunityPostResponse update(
			@PathVariable long id,
			@Valid @RequestBody UpdateCommunityPostRequest request,
			HttpServletRequest httpRequest) {
		CsrfGuard.requireMatchingHeader(httpRequest);
		long userId = currentUserId();
		return communityPostService.update(userId, id, request);
	}

	@PostMapping("/{id}/recommend")
	public ResponseEntity<Void> recommend(@PathVariable long id, HttpServletRequest httpRequest) {
		CsrfGuard.requireMatchingHeader(httpRequest);
		long userId = currentUserId();
		communityPostRecommendService.recommend(userId, id);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}/recommend")
	public ResponseEntity<Void> cancelRecommend(@PathVariable long id, HttpServletRequest httpRequest) {
		CsrfGuard.requireMatchingHeader(httpRequest);
		long userId = currentUserId();
		communityPostRecommendService.cancelRecommend(userId, id);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable long id, HttpServletRequest httpRequest) {
		CsrfGuard.requireMatchingHeader(httpRequest);
		long userId = currentUserId();
		communityPostService.delete(userId, id);
		return ResponseEntity.noContent().build();
	}

	private long currentUserId() {
		return optionalCurrentUserId()
				.orElseThrow(() -> new BadCredentialsException("Not authenticated"));
	}

	private java.util.Optional<Long> optionalCurrentUserId() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()
				|| !(authentication.getPrincipal() instanceof AppUserDetails principal)) {
			return java.util.Optional.empty();
		}
		return java.util.Optional.of(principal.getUser().getId());
	}
}