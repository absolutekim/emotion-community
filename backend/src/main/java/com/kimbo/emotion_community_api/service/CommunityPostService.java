package com.kimbo.emotion_community_api.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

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
import com.kimbo.emotion_community_api.dto.CommunityPostSummaryResponse;
import com.kimbo.emotion_community_api.dto.CreateCommunityPostRequest;
import com.kimbo.emotion_community_api.dto.UpdateCommunityPostRequest;
import com.kimbo.emotion_community_api.entity.CommunityPost;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.NicknamePolicy;
import com.kimbo.emotion_community_api.support.WithdrawnAuthorContent;

import jakarta.persistence.EntityManager;

@Service
public class CommunityPostService {

	private final CommunityPostRepository communityPostRepository;
	private final CommunityPostRecommendRepository communityPostRecommendRepository;
	private final UserRepository userRepository;
	private final CommunityPostImageService communityPostImageService;
	private final TodayEmotionPublicDisplayService todayEmotionPublicDisplayService;
	private final UserProfileAvatarDisplayService userProfileAvatarDisplayService;
	private final EntityManager entityManager;

	public CommunityPostService(
			CommunityPostRepository communityPostRepository,
			CommunityPostRecommendRepository communityPostRecommendRepository,
			UserRepository userRepository,
			CommunityPostImageService communityPostImageService,
			TodayEmotionPublicDisplayService todayEmotionPublicDisplayService,
			UserProfileAvatarDisplayService userProfileAvatarDisplayService,
			EntityManager entityManager) {
		this.communityPostRepository = communityPostRepository;
		this.communityPostRecommendRepository = communityPostRecommendRepository;
		this.userRepository = userRepository;
		this.communityPostImageService = communityPostImageService;
		this.todayEmotionPublicDisplayService = todayEmotionPublicDisplayService;
		this.userProfileAvatarDisplayService = userProfileAvatarDisplayService;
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
	public CommunityPostListPageResponse listPublicByPageNumber(
			Long viewerUserId,
			int page,
			int pageSize,
			Long focusPostId) {
		if (pageSize < 1 || pageSize > 50) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Limit must be between 1 and 50");
		}
		if (page < 1) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page must be at least 1");
		}

		long totalCount = communityPostRepository.count();
		int totalPages = totalCount == 0 ? 0 : (int) Math.ceil((double) totalCount / pageSize);
		int resolvedPage = page;
		if (focusPostId != null) {
			resolvedPage = resolvePublicPageForPost(focusPostId, pageSize);
		} else if (totalPages > 0 && resolvedPage > totalPages) {
			resolvedPage = totalPages;
		}

		if (totalCount == 0) {
			return CommunityPostListPageResponse.empty(pageSize);
		}

		List<CommunityPost> pagePosts = communityPostRepository.findAllWithAuthorByOrderByCreatedAtDescIdDesc(
				PageRequest.of(resolvedPage - 1, pageSize));
		return buildNumberedListResponse(pagePosts, resolvedPage, pageSize, totalCount, totalPages);
	}

	@Transactional(readOnly = true)
	public CommunityPostResponse getPublic(Long viewerUserId, long postId) {
		CommunityPost post = communityPostRepository.findByIdWithAuthor(postId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		long recommendCount = recommendCountForPost(post.getId());
		boolean recommendedByMe = viewerUserId != null
				&& communityPostRecommendRepository.existsByPost_IdAndUser_Id(post.getId(), viewerUserId);
		return toResponse(post, recommendCount, recommendedByMe);
	}

	public int resolvePublicPageForPost(long postId, int pageSize) {
		if (pageSize < 1 || pageSize > 50) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Limit must be between 1 and 50");
		}
		CommunityPost anchor = communityPostRepository.findById(postId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		entityManager.refresh(anchor);
		Instant anchorCreatedAt = cursorForDatabase(anchor.getCreatedAt());
		long newerCount = communityPostRepository.countNewerThan(anchorCreatedAt, anchor.getId());
		int rank = Math.toIntExact(newerCount) + 1;
		return (rank - 1) / pageSize + 1;
	}

	private CommunityPostListPageResponse buildNumberedListResponse(
			List<CommunityPost> page,
			int pageNumber,
			int pageSize,
			long totalCount,
			int totalPages) {
		if (page.isEmpty()) {
			return new CommunityPostListPageResponse(
					List.of(), pageNumber < totalPages, null, pageNumber, pageSize, totalCount, totalPages);
		}
		Set<Long> authorIds = page.stream()
				.filter(post -> post.getAuthor() != null && !post.isAuthorWithdrawn())
				.map(post -> post.getAuthor().getId())
				.collect(Collectors.toCollection(HashSet::new));
		Map<Long, String> todayEmotions = todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(authorIds);
		Map<Long, String> avatarUrls = userProfileAvatarDisplayService.resolveAvatarViewUrls(authorIds);
		List<CommunityPostSummaryResponse> items = page.stream()
				.map(post -> toSummaryResponse(post, todayEmotions, avatarUrls))
				.toList();
		boolean hasMore = pageNumber < totalPages;
		return new CommunityPostListPageResponse(
				items, hasMore, null, pageNumber, pageSize, totalCount, totalPages);
	}

	private static Instant cursorForDatabase(Instant instant) {
		return instant.truncatedTo(ChronoUnit.SECONDS);
	}

	@Transactional
	public CommunityPostResponse update(long userId, long postId, UpdateCommunityPostRequest request) {
		CommunityPost post = communityPostRepository.findByIdAndAuthor_Id(postId, userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		assertPostMutable(post);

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
		assertPostMutable(post);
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

	private CommunityPostSummaryResponse toSummaryResponse(
			CommunityPost post,
			Map<Long, String> todayEmotions,
			Map<Long, String> avatarUrls) {
		if (post.isAuthorWithdrawn()) {
			return new CommunityPostSummaryResponse(
					post.getId(),
					post.getTitle(),
					WithdrawnAuthorContent.AUTHOR_DISPLAY_NAME,
					post.getCreatedAt(),
					null,
					null,
					true);
		}
		User author = post.getAuthor();
		return new CommunityPostSummaryResponse(
				post.getId(),
				post.getTitle(),
				NicknamePolicy.publicDisplayName(author),
				post.getCreatedAt(),
				todayEmotionPublicDisplayService.authorTodayEmotionForApi(author, todayEmotions),
				userProfileAvatarDisplayService.authorAvatarViewUrlForApi(author.getId(), avatarUrls),
				false);
	}

	private CommunityPostResponse toResponse(CommunityPost post, long recommendCount, boolean recommendedByMe) {
		if (post.isAuthorWithdrawn()) {
			return new CommunityPostResponse(
					post.getId(),
					post.getTitle(),
					post.getBody(),
					0L,
					WithdrawnAuthorContent.AUTHOR_DISPLAY_NAME,
					post.getCreatedAt(),
					recommendCount,
					false,
					null,
					null,
					null,
					true);
		}
		User author = post.getAuthor();
		String imageViewUrl = communityPostImageService.presignViewUrl(post.getImageObjectKey());
		Map<Long, String> todayEmotions = todayEmotionPublicDisplayService
				.resolveAuthorTodayEmotions(Set.of(author.getId()));
		Map<Long, String> avatarUrls = userProfileAvatarDisplayService.resolveAvatarViewUrls(Set.of(author.getId()));
		return new CommunityPostResponse(
				post.getId(),
				post.getTitle(),
				post.getBody(),
				author.getId(),
				NicknamePolicy.publicDisplayName(author),
				post.getCreatedAt(),
				recommendCount,
				recommendedByMe,
				imageViewUrl,
				todayEmotionPublicDisplayService.authorTodayEmotionForApi(author, todayEmotions),
				userProfileAvatarDisplayService.authorAvatarViewUrlForApi(author.getId(), avatarUrls),
				false);
	}

	static void assertPostMutable(CommunityPost post) {
		if (post.isAuthorWithdrawn()) {
			throw new ResponseStatusException(HttpStatus.GONE, "삭제된 게시글입니다.");
		}
	}

	static void assertPostCommentable(CommunityPost post) {
		if (post.isAuthorWithdrawn()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "삭제된 게시글에는 댓글을 작성할 수 없습니다.");
		}
	}
}