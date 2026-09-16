package com.kimbo.emotion_community_api.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.dao.CommunityPostRecommendRepository;
import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.CommunityPostResponse;
import com.kimbo.emotion_community_api.dto.CreateCommunityPostRequest;
import com.kimbo.emotion_community_api.dto.UpdateCommunityPostRequest;
import com.kimbo.emotion_community_api.entity.CommunityPost;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.NicknamePolicy;

@Service
public class CommunityPostService {

	private final CommunityPostRepository communityPostRepository;
	private final CommunityPostRecommendRepository communityPostRecommendRepository;
	private final UserRepository userRepository;

	public CommunityPostService(
			CommunityPostRepository communityPostRepository,
			CommunityPostRecommendRepository communityPostRecommendRepository,
			UserRepository userRepository) {
		this.communityPostRepository = communityPostRepository;
		this.communityPostRecommendRepository = communityPostRecommendRepository;
		this.userRepository = userRepository;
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

		CommunityPost saved = communityPostRepository.save(new CommunityPost(author, title, body));
		return toResponse(saved, 0, false);
	}

	@Transactional(readOnly = true)
	public List<CommunityPostResponse> listPublic(Long viewerUserId) {
		List<CommunityPost> posts = communityPostRepository.findAllWithAuthorByOrderByCreatedAtDescIdDesc();
		if (posts.isEmpty()) {
			return List.of();
		}
		List<Long> postIds = posts.stream().map(CommunityPost::getId).toList();
		Map<Long, Long> countsByPostId = loadRecommendCounts(postIds);
		Set<Long> recommendedPostIds = viewerUserId == null
				? Set.of()
				: communityPostRecommendRepository.findPostIdsRecommendedByUser(viewerUserId, postIds);

		return posts.stream()
				.map(post -> toResponse(
						post,
						countsByPostId.getOrDefault(post.getId(), 0L),
						recommendedPostIds.contains(post.getId())))
				.toList();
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
		communityPostRepository.delete(post);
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
		return new CommunityPostResponse(
				post.getId(),
				post.getTitle(),
				post.getBody(),
				author.getId(),
				NicknamePolicy.publicDisplayName(author),
				post.getCreatedAt(),
				recommendCount,
				recommendedByMe);
	}
}