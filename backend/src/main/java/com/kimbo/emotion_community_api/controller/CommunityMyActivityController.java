package com.kimbo.emotion_community_api.controller;

import java.util.List;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.kimbo.emotion_community_api.dto.MyCommunityCommentItem;
import com.kimbo.emotion_community_api.dto.MyCommunityPostItem;
import com.kimbo.emotion_community_api.security.AppUserDetails;
import com.kimbo.emotion_community_api.service.CommunityMyActivityService;

@RestController
@RequestMapping("/api/community/me")
public class CommunityMyActivityController {

	private final CommunityMyActivityService communityMyActivityService;

	public CommunityMyActivityController(CommunityMyActivityService communityMyActivityService) {
		this.communityMyActivityService = communityMyActivityService;
	}

	@GetMapping("/posts")
	public List<MyCommunityPostItem> myPosts() {
		return communityMyActivityService.listMyPosts(currentUserId());
	}

	@GetMapping("/comments")
	public List<MyCommunityCommentItem> myComments() {
		return communityMyActivityService.listMyComments(currentUserId());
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