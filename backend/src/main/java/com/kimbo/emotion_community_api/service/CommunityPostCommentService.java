package com.kimbo.emotion_community_api.service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.dao.CommunityPostCommentRepository;
import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.CommunityPostCommentResponse;
import com.kimbo.emotion_community_api.dto.CreateCommunityPostCommentRequest;
import com.kimbo.emotion_community_api.dto.UpdateCommunityPostCommentRequest;
import com.kimbo.emotion_community_api.entity.CommunityPost;
import com.kimbo.emotion_community_api.entity.CommunityPostComment;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.NicknamePolicy;
import com.kimbo.emotion_community_api.support.WithdrawnAuthorContent;

@Service
public class CommunityPostCommentService {

	private static final String DELETED_BODY = "삭제된 댓글입니다";

	private final CommunityPostCommentRepository commentRepository;
	private final CommunityPostRepository postRepository;
	private final UserRepository userRepository;
	private final CommunityReplyNotificationService replyNotificationService;
	private final TodayEmotionPublicDisplayService todayEmotionPublicDisplayService;
	private final UserProfileAvatarDisplayService userProfileAvatarDisplayService;

	public CommunityPostCommentService(
			CommunityPostCommentRepository commentRepository,
			CommunityPostRepository postRepository,
			UserRepository userRepository,
			CommunityReplyNotificationService replyNotificationService,
			TodayEmotionPublicDisplayService todayEmotionPublicDisplayService,
			UserProfileAvatarDisplayService userProfileAvatarDisplayService) {
		this.commentRepository = commentRepository;
		this.postRepository = postRepository;
		this.userRepository = userRepository;
		this.replyNotificationService = replyNotificationService;
		this.todayEmotionPublicDisplayService = todayEmotionPublicDisplayService;
		this.userProfileAvatarDisplayService = userProfileAvatarDisplayService;
	}

	@Transactional(readOnly = true)
	public List<CommunityPostCommentResponse> listForPost(long postId) {
		if (!postRepository.existsById(postId)) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}
		List<CommunityPostComment> comments = commentRepository.findByPost_IdOrderByCreatedAtAscIdAsc(postId);
		Set<Long> authorIds = comments.stream()
				.filter(comment -> !comment.isDeleted() && !comment.isAuthorWithdrawn())
				.filter(comment -> comment.getAuthor() != null)
				.map(comment -> comment.getAuthor().getId())
				.collect(Collectors.toCollection(HashSet::new));
		Map<Long, String> todayEmotions = todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(authorIds);
		Map<Long, String> avatarUrls = userProfileAvatarDisplayService.resolveAvatarViewUrls(authorIds);
		return comments.stream()
				.map(comment -> toResponse(comment, todayEmotions, avatarUrls))
				.toList();
	}

	@Transactional
	public CommunityPostCommentResponse create(long userId, long postId, CreateCommunityPostCommentRequest request) {
		String body = request.body() == null ? "" : request.body().trim();
		if (body.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Comment body must not be blank");
		}

		CommunityPost post = postRepository.findById(postId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		CommunityPostService.assertPostCommentable(post);

		User author = userRepository.findById(userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

		CommunityPostComment parent = resolveParentForNewComment(request.parentId(), post);

		CommunityPostComment saved = commentRepository.save(new CommunityPostComment(post, author, body, parent));
		if (parent != null) {
			replyNotificationService.createForReplyIfNeeded(parent, saved);
		}
		Map<Long, String> todayEmotions = todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(Set.of(author.getId()));
		Map<Long, String> avatarUrls = userProfileAvatarDisplayService.resolveAvatarViewUrls(Set.of(author.getId()));
		return toResponse(saved, todayEmotions, avatarUrls);
	}

	private CommunityPostComment resolveParentForNewComment(Long parentId, CommunityPost post) {
		if (parentId == null) {
			return null;
		}
		CommunityPostComment parent = commentRepository.findById(parentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (!Objects.equals(parent.getPost().getId(), post.getId())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Parent comment belongs to another post");
		}
		if (parent.isDeleted() || parent.isAuthorWithdrawn()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot reply to deleted comment");
		}
		return parent;
	}

	@Transactional
	public CommunityPostCommentResponse update(long userId, long commentId, UpdateCommunityPostCommentRequest request) {
		String body = request.body() == null ? "" : request.body().trim();
		if (body.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Comment body must not be blank");
		}

		CommunityPostComment comment = commentRepository.findByIdAndAuthor_Id(commentId, userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (comment.isDeleted() || comment.isAuthorWithdrawn()) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}
		comment.updateBody(body);
		long authorId = comment.getAuthor().getId();
		Map<Long, String> todayEmotions = todayEmotionPublicDisplayService.resolveAuthorTodayEmotions(Set.of(authorId));
		Map<Long, String> avatarUrls = userProfileAvatarDisplayService.resolveAvatarViewUrls(Set.of(authorId));
		return toResponse(comment, todayEmotions, avatarUrls);
	}

	@Transactional
	public void delete(long userId, long commentId) {
		CommunityPostComment comment = commentRepository.findByIdAndAuthor_Id(commentId, userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (commentRepository.existsByParent_Id(commentId)) {
			comment.markDeleted();
			return;
		}
		commentRepository.delete(comment);
	}

	private CommunityPostCommentResponse toResponse(
			CommunityPostComment comment,
			Map<Long, String> todayEmotions,
			Map<Long, String> avatarUrls) {
		Long parentId = comment.getParent() == null ? null : comment.getParent().getId();
		if (comment.isAuthorWithdrawn()) {
			return new CommunityPostCommentResponse(
					comment.getId(),
					comment.getPost().getId(),
					parentId,
					comment.getBody(),
					0L,
					WithdrawnAuthorContent.AUTHOR_DISPLAY_NAME,
					comment.getCreatedAt(),
					false,
					null,
					null,
					true);
		}
		if (comment.isDeleted()) {
			return new CommunityPostCommentResponse(
					comment.getId(),
					comment.getPost().getId(),
					parentId,
					DELETED_BODY,
					0L,
					"",
					comment.getCreatedAt(),
					true,
					null,
					null,
					false);
		}
		User author = comment.getAuthor();
		return new CommunityPostCommentResponse(
				comment.getId(),
				comment.getPost().getId(),
				parentId,
				comment.getBody(),
				author.getId(),
				NicknamePolicy.publicDisplayName(author),
				comment.getCreatedAt(),
				false,
				todayEmotionPublicDisplayService.authorTodayEmotionForApi(author, todayEmotions),
				userProfileAvatarDisplayService.authorAvatarViewUrlForApi(author.getId(), avatarUrls),
				false);
	}
}