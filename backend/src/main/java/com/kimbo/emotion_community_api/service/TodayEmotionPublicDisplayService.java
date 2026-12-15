package com.kimbo.emotion_community_api.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.dao.DiaryRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.entity.Diary;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.DiaryLocalDates;

@Service
public class TodayEmotionPublicDisplayService {

	public static final ZoneId KOREA_ZONE = ZoneId.of("Asia/Seoul");

	private final UserRepository userRepository;
	private final DiaryRepository diaryRepository;
	private final Clock clock;

	public TodayEmotionPublicDisplayService(
			UserRepository userRepository,
			DiaryRepository diaryRepository,
			Clock clock) {
		this.userRepository = userRepository;
		this.diaryRepository = diaryRepository;
		this.clock = clock;
	}

	/**
	 * API 필드 {@code authorTodayEmotion} 값.
	 * <ul>
	 * <li>null — 비공개 사용자 (필드 미포함 / 노출 금지)</li>
	 * <li>빈 문자열 — 공개이지만 오늘(한국 시간) 일기 없음 → 클라이언트에서 '없음' 표시</li>
	 * <li>그 외 — 저장된 감정 라벨 (일기 본문은 절대 포함하지 않음)</li>
	 * </ul>
	 */
	@Transactional(readOnly = true)
	public Map<Long, String> resolveAuthorTodayEmotions(Collection<Long> authorIds) {
		if (authorIds == null || authorIds.isEmpty()) {
			return Map.of();
		}
		Set<Long> uniqueIds = new HashSet<>(authorIds);
		Map<Long, String> result = new HashMap<>();
		Set<Long> publicUserIds = new HashSet<>();
		for (User user : userRepository.findAllById(uniqueIds)) {
			if (user.isTodayEmotionPublic()) {
				publicUserIds.add(user.getId());
				result.put(user.getId(), "");
			}
		}
		if (publicUserIds.isEmpty()) {
			return result;
		}

		LocalDate todayKorea = LocalDate.now(clock.withZone(KOREA_ZONE));
		var start = DiaryLocalDates.startOfDayInclusive(todayKorea, KOREA_ZONE);
		var end = DiaryLocalDates.startOfNextDayExclusive(todayKorea, KOREA_ZONE);

		Set<Long> filled = new HashSet<>();
		for (Diary diary : diaryRepository.findDiariesForUsersInCreatedAtRange(publicUserIds, start, end)) {
			long userId = diary.getUser().getId();
			if (!publicUserIds.contains(userId) || filled.contains(userId)) {
				continue;
			}
			result.put(userId, diary.getEmotion() == null ? "" : diary.getEmotion());
			filled.add(userId);
		}
		return result;
	}

	public String authorTodayEmotionForApi(User author, Map<Long, String> batch) {
		if (author == null || !author.isTodayEmotionPublic()) {
			return null;
		}
		return batch.getOrDefault(author.getId(), "");
	}

	@Transactional(readOnly = true)
	public String resolveTodayEmotionForUser(User user) {
		if (user == null || !user.isTodayEmotionPublic()) {
			return null;
		}
		return resolveAuthorTodayEmotions(List.of(user.getId())).getOrDefault(user.getId(), "");
	}
}