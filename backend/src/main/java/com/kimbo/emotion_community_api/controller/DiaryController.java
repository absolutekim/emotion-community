package com.kimbo.emotion_community_api.controller;

import java.time.Instant;
import java.util.List;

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

import com.kimbo.emotion_community_api.dto.CreateDiaryRequest;
import com.kimbo.emotion_community_api.dto.DiaryListPageResponse;
import com.kimbo.emotion_community_api.dto.DiaryResponse;
import com.kimbo.emotion_community_api.dto.SelfTodayEmotionResponse;
import com.kimbo.emotion_community_api.dto.UpdateDiaryRequest;
import com.kimbo.emotion_community_api.security.AppUserDetails;
import com.kimbo.emotion_community_api.security.CsrfGuard;
import com.kimbo.emotion_community_api.service.DiaryService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/diaries")
public class DiaryController {

	private final DiaryService diaryService;

	public DiaryController(DiaryService diaryService) {
		this.diaryService = diaryService;
	}

	@PostMapping
	public ResponseEntity<DiaryResponse> create(
			@Valid @RequestBody CreateDiaryRequest request,
			HttpServletRequest httpRequest) {
		CsrfGuard.requireMatchingHeader(httpRequest);
		long userId = currentUserId();
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(diaryService.create(userId, request, httpRequest.getSession(false)));
	}

	@GetMapping
	public DiaryListPageResponse list(
			@RequestParam(defaultValue = "20") int limit,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant cursorCreatedAt,
			@RequestParam(required = false) Long cursorId) {
		long userId = currentUserId();
		return diaryService.listPageForUser(userId, limit, cursorCreatedAt, cursorId);
	}

	@GetMapping("/calendar")
	public List<DiaryResponse> calendarMonth(
			@RequestParam int year,
			@RequestParam int month,
			@RequestParam(required = false) String timeZone) {
		long userId = currentUserId();
		return diaryService.listForUserInCalendarMonth(userId, year, month, timeZone);
	}

	@GetMapping("/today-emotion")
	public SelfTodayEmotionResponse todayEmotion() {
		long userId = currentUserId();
		return diaryService.getSelfTodayEmotion(userId);
	}

	@PutMapping("/{id}")
	public DiaryResponse update(
			@PathVariable long id,
			@Valid @RequestBody UpdateDiaryRequest request,
			HttpServletRequest httpRequest) {
		CsrfGuard.requireMatchingHeader(httpRequest);
		long userId = currentUserId();
		return diaryService.update(userId, id, request);
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable long id, HttpServletRequest httpRequest) {
		CsrfGuard.requireMatchingHeader(httpRequest);
		long userId = currentUserId();
		diaryService.delete(userId, id);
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