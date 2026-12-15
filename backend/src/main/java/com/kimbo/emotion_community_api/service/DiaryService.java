package com.kimbo.emotion_community_api.service;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.TimeZone;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import jakarta.persistence.EntityManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.dao.DiaryRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.AnalyzeEmotionResponse;
import com.kimbo.emotion_community_api.dto.CreateDiaryRequest;
import com.kimbo.emotion_community_api.dto.DiaryListPageResponse;
import com.kimbo.emotion_community_api.dto.DiaryResponse;
import com.kimbo.emotion_community_api.dto.SelfTodayEmotionResponse;
import com.kimbo.emotion_community_api.dto.UpdateDiaryRequest;
import com.kimbo.emotion_community_api.entity.Diary;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.exception.EmotionInferenceUnavailableException;
import com.kimbo.emotion_community_api.support.DiaryContentValidator;
import com.kimbo.emotion_community_api.support.DiaryLocalDates;

import jakarta.servlet.http.HttpSession;

@Service
public class DiaryService {

	private final DiaryRepository diaryRepository;
	private final UserRepository userRepository;
	private final EmotionInferenceService emotionInferenceService;
	private final EmotionPreviewSessionCache previewSessionCache;
	private final EntityManager entityManager;
	private final DiaryContentValidator diaryContentValidator;
	private final TodayEmotionPublicDisplayService todayEmotionPublicDisplayService;

	public DiaryService(
			DiaryRepository diaryRepository,
			UserRepository userRepository,
			EmotionInferenceService emotionInferenceService,
			EmotionPreviewSessionCache previewSessionCache,
			EntityManager entityManager,
			DiaryContentValidator diaryContentValidator,
			TodayEmotionPublicDisplayService todayEmotionPublicDisplayService) {
		this.diaryRepository = diaryRepository;
		this.userRepository = userRepository;
		this.emotionInferenceService = emotionInferenceService;
		this.previewSessionCache = previewSessionCache;
		this.entityManager = entityManager;
		this.diaryContentValidator = diaryContentValidator;
		this.todayEmotionPublicDisplayService = todayEmotionPublicDisplayService;
	}

	@Transactional
	public DiaryResponse create(long userId, CreateDiaryRequest request, HttpSession session) {
		String content = request.content() == null ? "" : request.content().trim();
		diaryContentValidator.validateTrimmedContent(content);

		String emotion = resolveEmotionForCreate(userId, content, session);

		User user = userRepository.findById(userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

		Diary saved = diaryRepository.save(new Diary(user, content, emotion));
		return toResponse(saved);
	}

	private String resolveEmotionForCreate(long userId, String content, HttpSession session) {
		if (session != null) {
			var cached = previewSessionCache.consumeMatchingEmotion(session, userId, content);
			if (cached.isPresent()) {
				return cached.get();
			}
		}
		AnalyzeEmotionResponse analyzed;
		try {
			analyzed = emotionInferenceService.analyze(content);
		}
		catch (EmotionInferenceUnavailableException ex) {
			throw ex;
		}
		return analyzed.emotion();
	}

	@Transactional(readOnly = true)
	public List<DiaryResponse> listForUser(long userId) {
		return diaryRepository.findByUser_IdOrderByCreatedAtDescIdDesc(userId).stream()
				.map(this::toResponse)
				.toList();
	}

	@Transactional(readOnly = true)
	public DiaryListPageResponse listPageForUser(
			long userId,
			int limit,
			Instant cursorCreatedAt,
			Long cursorId) {
		if (limit < 1 || limit > 50) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Limit must be between 1 and 50");
		}
		if ((cursorCreatedAt == null) != (cursorId == null)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cursor createdAt and id must be provided together");
		}

		Instant cursorCreatedAtDb = resolveCursorCreatedAt(userId, cursorCreatedAt, cursorId);
		List<Diary> fetched = cursorCreatedAtDb == null
				? diaryRepository.findByUser_IdOrderByCreatedAtDescIdDesc(userId, PageRequest.of(0, limit + 1))
				: diaryRepository.findDiaryPageAfterCursor(
						userId,
						cursorCreatedAtDb,
						cursorId,
						PageRequest.of(0, limit + 1));
		boolean hasMore = fetched.size() > limit;
		List<Diary> page = hasMore ? fetched.subList(0, limit) : fetched;
		List<DiaryResponse> items = page.stream().map(this::toResponse).toList();
		return new DiaryListPageResponse(items, hasMore);
	}

	@Transactional(readOnly = true)
	public List<DiaryResponse> listForUserInCalendarMonth(long userId, int year, int month, String timeZoneId) {
		if (month < 1 || month > 12) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Month must be between 1 and 12");
		}
		ZoneId zone = resolveZone(timeZoneId);
		var start = DiaryLocalDates.startOfMonthInclusive(year, month, zone);
		var end = DiaryLocalDates.startOfNextMonthExclusive(year, month, zone);
		return diaryRepository
				.findByUser_IdAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtDescIdDesc(
						userId, start, end)
				.stream()
				.map(this::toResponse)
				.toList();
	}

	private static ZoneId resolveZone(String timeZoneId) {
		if (timeZoneId == null || timeZoneId.isBlank()) {
			return ZoneId.of("Asia/Seoul");
		}
		String normalized = timeZoneId.trim();
		if (normalized.equalsIgnoreCase("Korea Standard Time")) {
			return ZoneId.of("Asia/Seoul");
		}
		try {
			return ZoneId.of(normalized);
		}
		catch (DateTimeException ex) {
			TimeZone legacy = TimeZone.getTimeZone(normalized);
			String legacyId = legacy.getID();
			boolean knownLegacy = !"GMT".equals(legacyId)
					|| "GMT".equalsIgnoreCase(normalized)
					|| "UTC".equalsIgnoreCase(normalized);
			if (knownLegacy) {
				return legacy.toZoneId();
			}
			if (normalized.toLowerCase().contains("korea")) {
				return ZoneId.of("Asia/Seoul");
			}
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid time zone");
		}
	}

	@Transactional
	public DiaryResponse update(long userId, long diaryId, UpdateDiaryRequest request) {
		Diary diary = diaryRepository.findByIdAndUser_Id(diaryId, userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		String content = request.content() == null ? "" : request.content().trim();
		diaryContentValidator.validateTrimmedContent(content);

		AnalyzeEmotionResponse analyzed;
		try {
			analyzed = emotionInferenceService.analyze(content);
		}
		catch (EmotionInferenceUnavailableException ex) {
			throw ex;
		}

		diary.updateContentAndEmotion(content, analyzed.emotion());
		return toResponse(diary);
	}

	@Transactional
	public void delete(long userId, long diaryId) {
		Diary diary = diaryRepository.findByIdAndUser_Id(diaryId, userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		diaryRepository.delete(diary);
	}

	@Transactional(readOnly = true)
	public SelfTodayEmotionResponse getSelfTodayEmotion(long userId) {
		User user = userRepository.findById(userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
		String authorTodayEmotion = todayEmotionPublicDisplayService.resolveTodayEmotionForUser(user);
		return new SelfTodayEmotionResponse(user.isTodayEmotionPublic(), authorTodayEmotion);
	}

	private DiaryResponse toResponse(Diary diary) {
		return new DiaryResponse(diary.getId(), diary.getContent(), diary.getEmotion(), diary.getCreatedAt());
	}

	private Instant resolveCursorCreatedAt(long userId, Instant cursorCreatedAt, Long cursorId) {
		if (cursorCreatedAt == null) {
			return null;
		}
		Diary anchor = diaryRepository.findByIdAndUser_Id(cursorId, userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid cursor"));
		entityManager.refresh(anchor);
		return cursorForDatabase(anchor.getCreatedAt());
	}

	/** Aligns instants with MySQL TIMESTAMP (second precision) for keyset predicates. */
	private static Instant cursorForDatabase(Instant instant) {
		return instant.truncatedTo(ChronoUnit.SECONDS);
	}
}