package com.kimbo.emotion_community_api.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.dao.CommunityPostRecommendRepository;
import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.CommunityPostListPageResponse;
import com.kimbo.emotion_community_api.dto.CommunityPostResponse;
import com.kimbo.emotion_community_api.dto.CreateCommunityPostRequest;
import com.kimbo.emotion_community_api.dto.UpdateCommunityPostRequest;
import com.kimbo.emotion_community_api.entity.CommunityPost;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.NicknamePolicy;

import jakarta.persistence.EntityManager;

@Service
public class CommunityPostService {

	private final CommunityPostRepository communityPostRepository;
	private final CommunityPostRecommendRepository communityPostRecommendRepository;
	private final UserRepository userRepository;
	private final CommunityPostImageService communityPostImageService;
	private final EntityManager entityManager;

	public CommunityPostService(
			CommunityPostRepository communityPostRepository,
			CommunityPostRecommendRepository communityPostRecommendRepository,
			UserRepository userRepository,
			CommunityPostImageService communityPostImageService,
			EntityManager entityManager) {
		this.communityPostRepository = communityPostRepository;
		this.communityPostRecommendRepository = communityPostRecommendRepository;
		this.userRepository = userRepository;
		this.communityPostImageService = communityPostImageService;
		this.entityManager = entityManager;
	}

	@Transactional
	public CommunityPostResponse create(long userId, CreateCommunityPostRequest request) {
		String title = request.title() == null ? "" : request.title().trim();
		String body = request.body() == null ? "" : request.body().trim();
		if (title.isEmpty() || body.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title and body must not be blank");
		}

		User author = userRepository.findById(userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

		CommunityPost post = new CommunityPost(author, title, body);
		CommunityPost saved = communityPostRepository.save(post);

		if (request.imageUploadId() != null) {
			String imageKey = communityPostImageService.attachPendingUpload(
					userId, request.imageUploadId(), saved.getId());
			saved.setImageObjectKey(imageKey);
		}

		return toResponse(saved, 0, false);
	}

	@Transactional(readOnly = true)
	public CommunityPostListPageResponse listPublicPage(
			Long viewerUserId,
			int limit,
			Instant cursorCreatedAt,
			Long cursorId) {
		if (limit < 1 || limit > 50) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Limit must be between 1 and 50");
		}
		if ((cursorCreatedAt == null) != (cursorId == null)) {
			throw new ResponseStatusException(
					HttpStatus.BAD_REQUEST, "Cursor createdAt and id must be provided together");
		}

		List<CommunityPost> fetched;
		if (cursorCreatedAt == null) {
			fetched = communityPostRepository.findAllWithAuthorByOrderByCreatedAtDescIdDesc(
					PageRequest.of(0, limit + 1));
		} else {
			Instant cursorCreatedAtDb = resolveCursorCreatedAt(cursorCreatedAt, cursorId);
			fetched = communityPostRepository.findPageWithAuthorBeforeCursor(
					cursorCreatedAtDb,
					cursorId,
					PageRequest.of(0, limit + 1));
		}
		return toPageResponse(viewerUserId, fetched, limit);
	}

	@Transactional(readOnly = true)
	public CommunityPostListPageResponse listPublicPageNewer(
			Long viewerUserId,
			int limit,
			Instant newerCursorCreatedAt,
			long newerCursorId) {
		if (limit < 1 || limit > 50) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Limit must be between 1 and 50");
		}
		if (newerCursorCreatedAt == null) {
			throw new ResponseStatusException(
					HttpStatus.BAD_REQUEST, "Newer cursor createdAt and id must be provided together");
		}
		Instant cursorCreatedAtDb = resolveCursorCreatedAt(newerCursorCreatedAt, newerCursorId);
		List<CommunityPost> fetched = communityPostRepository.findPageWithAuthorNewerThanCursor(
				cursorCreatedAtDb,
				newerCursorId,
				PageRequest.of(0, limit + 1));
		boolean hasMoreNewer = fetched.size() > limit;
		List<CommunityPost> page = hasMoreNewer ? fetched.subList(0, limit) : fetched;
		return buildListResponse(viewerUserId, page, hasMoreNewer, hasMoreNewer);
	}

	@Transactional(readOnly = true)
	public CommunityPostListPageResponse listPublicAround(Long viewerUserId, long postId, int limit) {
		if (limit < 1 || limit > 50) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Limit must be between 1 and 50");
		}
		CommunityPost anchor = communityPostRepository.findByIdWithAuthor(postId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		entityManager.refresh(anchor);
		Instant anchorCreatedAt = cursorForDatabase(anchor.getCreatedAt());
		int limitNewer = limit / 2;
		int limitOlder = limit - limitNewer;

		List<CommunityPost> newerFetched = communityPostRepository.findPageWithAuthorNewerThanCursor(
				anchorCreatedAt,
				anchor.getId(),
				PageRequest.of(0, limitNewer + 1));
		List<CommunityPost> olderFetched = communityPostRepository.findPageWithAuthorFromAnchorInclusive(
				anchorCreatedAt,
				anchor.getId(),
				PageRequest.of(0, limitOlder + 1));

		boolean hasMoreNewer = newerFetched.size() > limitNewer;
		boolean hasMoreOlder = olderFetched.size() > limitOlder;
		List<CommunityPost> newerPage = hasMoreNewer
				? newerFetched.subList(0, limitNewer)
				: newerFetched;
		List<CommunityPost> olderPage = hasMoreOlder
				? olderFetched.subList(0, limitOlder)
				: olderFetched;

		List<CommunityPost> merged = new ArrayList<>(newerPage.size() + olderPage.size());
		merged.addAll(newerPage);
		merged.addAll(olderPage);
		return buildListResponse(viewerUserId, merged, hasMoreOlder, hasMoreNewer);
	}

	private CommunityPostListPageResponse toPageResponse(Long viewerUserId, List<CommunityPost> fetched, int limit) {
		boolean hasMore = fetched.size() > limit;
		List<CommunityPost> page = hasMore ? fetched.subList(0, limit) : fetched;
		return buildListResponse(viewerUserId, page, hasMore, null);
	}

	private CommunityPostListPageResponse buildListResponse(
			Long viewerUserId,
			List<CommunityPost> page,
			boolean hasMore,
			Boolean hasMoreNewer) {
		if (page.isEmpty()) {
			return new CommunityPostListPageResponse(List.of(), false, hasMoreNewer);
		}
		List<Long> postIds = page.stream().map(CommunityPost::getId).toList();
		Map<Long, Long> countsByPostId = loadRecommendCounts(postIds);
		Set<Long> recommendedPostIds = viewerUserId == null
				? Set.of()
				: communityPostRecommendRepository.findPostIdsRecommendedByUser(viewerUserId, postIds);
		List<CommunityPostResponse> items = page.stream()
				.map(post -> toResponse(
						post,
						countsByPostId.getOrDefault(post.getId(), 0L),
						recommendedPostIds.contains(post.getId())))
				.toList();
		return new CommunityPostListPageResponse(items, hasMore, hasMoreNewer);
	}

	private Instant resolveCursorCreatedAt(Instant cursorCreatedAt, long cursorId) {
		if (cursorCreatedAt == null) {
			return null;
		}
		CommunityPost anchor = communityPostRepository.findById(cursorId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid cursor"));
		entityManager.refresh(anchor);
		return cursorForDatabase(anchor.getCreatedAt());
	}

	private static Instant cursorForDatabase(Instant instant) {
		return instant.truncatedTo(ChronoUnit.SECONDS);
	}

	@Transactional
	public CommunityPostResponse update(long userId, long postId, UpdateCommunityPostRequest request) {
		CommunityPost post = communityPostRepository.findByIdAndAuthor_Id(postId, userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

		String title = request.title() == null ? "" : request.title().trim();
		String body = request.body() == null ? "" : request.body().trim();
		if (title.isEmpty() || body.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title and body must not be blank");
		}

		post.updateTitleAndBody(title, body);
		long recommendCount = recommendCountForPost(post.getId());
		boolean recommendedByMe = communityPostRecommendRepository.existsByPost_IdAndUser_Id(post.getId(), userId);
		return toResponse(post, recommendCount, recommendedByMe);
	}

	@Transactional
	public void delete(long userId, long postId) {
		CommunityPost post = communityPostRepository.findByIdAndAuthor_Id(postId, userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		String imageKey = post.getImageObjectKey();
		if (imageKey != null && !imageKey.isBlank()) {
			communityPostImageService.retainPostImageDeleteTarget(postId, imageKey);
		}
		communityPostRepository.delete(post);
		schedulePostImageDeleteAfterCommit(imageKey);
	}

	private void schedulePostImageDeleteAfterCommit(String imageKey) {
		if (imageKey == null || imageKey.isBlank()) {
			return;
		}
		String keyToDelete = imageKey;
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			communityPostImageService.completePostImageS3Deletion(keyToDelete);
			return;
		}
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				communityPostImageService.completePostImageS3Deletion(keyToDelete);
			}
		});
	}

	private Map<Long, Long> loadRecommendCounts(List<Long> postIds) {
		Map<Long, Long> counts = new HashMap<>();
		for (Object[] row : communityPostRecommendRepository.countGroupedByPostId(postIds)) {
			long postId = (Long) row[0];
			long count = (Long) row[1];
			counts.put(postId, count);
		}
		return counts;
	}

	private long recommendCountForPost(long postId) {
		return loadRecommendCounts(List.of(postId)).getOrDefault(postId, 0L);
	}

	private CommunityPostResponse toResponse(CommunityPost post, long recommendCount, boolean recommendedByMe) {
		User author = post.getAuthor();
		String imageViewUrl = communityPostImageService.presignViewUrl(post.getImageObjectKey());
		return new CommunityPostResponse(
				post.getId(),
				post.getTitle(),
				post.getBody(),
				author.getId(),
				NicknamePolicy.publicDisplayName(author),
				post.getCreatedAt(),
				recommendCount,
				recommendedByMe,
				imageViewUrl);
	}
}