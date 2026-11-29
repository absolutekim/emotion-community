package com.kimbo.emotion_community_api.controller;

import java.util.List;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.kimbo.emotion_community_api.dto.CommunityReplyNotificationItem;
import com.kimbo.emotion_community_api.security.AppUserDetails;
import com.kimbo.emotion_community_api.service.CommunityReplyNotificationService;

@RestController
@RequestMapping("/api/community/notifications")
public class CommunityReplyNotificationController {

	private final CommunityReplyNotificationService notificationService;

	public CommunityReplyNotificationController(CommunityReplyNotificationService notificationService) {
		this.notificationService = notificationService;
	}

	@GetMapping
	public List<CommunityReplyNotificationItem> list() {
		return notificationService.listForRecipient(currentUserId());
	}

	@PostMapping("/{id}/read")
	public CommunityReplyNotificationItem markRead(@PathVariable long id) {
		return notificationService.markRead(currentUserId(), id);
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