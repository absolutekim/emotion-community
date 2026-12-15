package com.kimbo.emotion_community_api.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.dao.CommunityPostCommentRepository;
import com.kimbo.emotion_community_api.dao.CommunityPostImageUploadRepository;
import com.kimbo.emotion_community_api.dao.CommunityPostRecommendRepository;
import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.CommunityReplyNotificationRepository;
import com.kimbo.emotion_community_api.dao.DiaryRepository;
import com.kimbo.emotion_community_api.dao.UserProfileAvatarUploadRepository;
import com.kimbo.emotion_community_api.dao.UserProfileBackgroundUploadRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.WithdrawRequest;
import com.kimbo.emotion_community_api.entity.CommunityPost;
import com.kimbo.emotion_community_api.entity.CommunityPostComment;
import com.kimbo.emotion_community_api.entity.CommunityPostImageUpload;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.entity.UserProfileAvatarUpload;
import com.kimbo.emotion_community_api.entity.UserProfileBackgroundUpload;
import com.kimbo.emotion_community_api.security.AppUserDetails;
import com.kimbo.emotion_community_api.service.S3ObjectDeleteQueueService.ScheduledObjectPurge;
import com.kimbo.emotion_community_api.support.WithdrawRateLimiter;
import com.kimbo.emotion_community_api.support.WithdrawnAuthorContent;

import jakarta.servlet.http.HttpServletRequest;

@Service
public class UserWithdrawalService {

	private final UserRepository userRepository;
	private final DiaryRepository diaryRepository;
	private final CommunityPostRepository postRepository;
	private final CommunityPostCommentRepository commentRepository;
	private final CommunityPostRecommendRepository recommendRepository;
	private final CommunityReplyNotificationRepository notificationRepository;
	private final CommunityPostImageUploadRepository postImageUploadRepository;
	private final UserProfileAvatarUploadRepository avatarUploadRepository;
	private final UserProfileBackgroundUploadRepository backgroundUploadRepository;
	private final PasswordEncoder passwordEncoder;
	private final WithdrawRateLimiter withdrawRateLimiter;
	private final S3ObjectDeleteQueueService s3ObjectDeleteQueueService;
	private final ApplicationEventPublisher applicationEventPublisher;

	public UserWithdrawalService(
			UserRepository userRepository,
			DiaryRepository diaryRepository,
			CommunityPostRepository postRepository,
			CommunityPostCommentRepository commentRepository,
			CommunityPostRecommendRepository recommendRepository,
			CommunityReplyNotificationRepository notificationRepository,
			CommunityPostImageUploadRepository postImageUploadRepository,
			UserProfileAvatarUploadRepository avatarUploadRepository,
			UserProfileBackgroundUploadRepository backgroundUploadRepository,
			PasswordEncoder passwordEncoder,
			WithdrawRateLimiter withdrawRateLimiter,
			S3ObjectDeleteQueueService s3ObjectDeleteQueueService,
			ApplicationEventPublisher applicationEventPublisher) {
		this.userRepository = userRepository;
		this.diaryRepository = diaryRepository;
		this.postRepository = postRepository;
		this.commentRepository = commentRepository;
		this.recommendRepository = recommendRepository;
		this.notificationRepository = notificationRepository;
		this.postImageUploadRepository = postImageUploadRepository;
		this.avatarUploadRepository = avatarUploadRepository;
		this.backgroundUploadRepository = backgroundUploadRepository;
		this.passwordEncoder = passwordEncoder;
		this.withdrawRateLimiter = withdrawRateLimiter;
		this.s3ObjectDeleteQueueService = s3ObjectDeleteQueueService;
		this.applicationEventPublisher = applicationEventPublisher;
	}

	@Transactional
	public void withdraw(WithdrawRequest request, HttpServletRequest httpRequest) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()
				|| !(authentication.getPrincipal() instanceof AppUserDetails principal)) {
			throw new BadCredentialsException("Not authenticated");
		}
		long userId = principal.getUser().getId();
		withdrawRateLimiter.assertAllowed(userId);

		if (request.currentPassword() == null || request.currentPassword().isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "비밀번호를 입력해 주세요.");
		}
		if (!Boolean.TRUE.equals(request.confirmed())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "회원 탈퇴 확인이 필요합니다.");
		}

		User user = userRepository.findByIdForUpdate(userId)
				.orElseThrow(() -> new BadCredentialsException("Not authenticated"));

		if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
			withdrawRateLimiter.recordFailure(userId);
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "현재 비밀번호가 올바르지 않습니다.");
		}

		withdrawRateLimiter.resetFailures(userId);
		String principalName = principal.getUsername();
		List<String> immediateS3Keys = new ArrayList<>();
		List<ScheduledObjectPurge> scheduledPurges = new ArrayList<>();

		collectUserObjectKeys(user, immediateS3Keys);
		diaryRepository.deleteByUser_Id(userId);
		recommendRepository.deleteByUser_Id(userId);
		notificationRepository.deleteByRecipient_Id(userId);
		notificationRepository.updateActorForReplyAuthor(userId, WithdrawnAuthorContent.AUTHOR_DISPLAY_NAME);

		List<CommunityPost> posts = postRepository.findByAuthor_IdOrderByCreatedAtDescIdDesc(userId);
		for (CommunityPost post : posts) {
			processWithdrawnAuthorPost(post, userId, immediateS3Keys);
		}

		List<CommunityPostComment> comments = commentRepository.findAllByAuthor_IdOrderByIdAsc(userId);
		Set<Long> remaining = new HashSet<>();
		comments.forEach(c -> remaining.add(c.getId()));
		while (!remaining.isEmpty()) {
			boolean progress = false;
			for (Long commentId : new ArrayList<>(remaining)) {
				List<CommunityPostComment> children = commentRepository.findByParent_Id(commentId);
				boolean childPending = children.stream().anyMatch(c -> remaining.contains(c.getId()));
				if (childPending) {
					continue;
				}
				CommunityPostComment comment = commentRepository.findById(commentId).orElseThrow();
				if (hasOtherUserInReplySubtree(commentId, userId)) {
					scrubNotificationsForWithdrawnComment(commentId);
					comment.markAuthorWithdrawn(WithdrawnAuthorContent.COMMENT_BODY);
					commentRepository.save(comment);
				}
				else {
					commentRepository.delete(comment);
				}
				remaining.remove(commentId);
				progress = true;
			}
			if (!progress) {
				for (Long commentId : new ArrayList<>(remaining)) {
					CommunityPostComment comment = commentRepository.findById(commentId).orElseThrow();
					scrubNotificationsForWithdrawnComment(commentId);
					comment.markAuthorWithdrawn(WithdrawnAuthorContent.COMMENT_BODY);
					commentRepository.save(comment);
					remaining.remove(commentId);
				}
			}
		}

		collectPendingUploadPurges(userId, scheduledPurges);
		deletePendingUploadRows(userId);

		userRepository.delete(user);

		s3ObjectDeleteQueueService.enqueueAllForDeleteAfterCommit(immediateS3Keys);
		s3ObjectDeleteQueueService.enqueueScheduledPurgesAfterCommit(scheduledPurges);

		var session = httpRequest.getSession(false);
		applicationEventPublisher.publishEvent(new UserWithdrawnEvent(principalName, session));
		SecurityContextHolder.clearContext();
	}

	private void processWithdrawnAuthorPost(CommunityPost post, long userId, List<String> s3Keys) {
		long postId = post.getId();
		if (post.getImageObjectKey() != null && !post.getImageObjectKey().isBlank()) {
			s3Keys.add(post.getImageObjectKey());
		}
		if (commentRepository.existsActiveCommentByOtherUserOnPost(postId, userId)) {
			notificationRepository.updatePostTitleForPostId(postId, WithdrawnAuthorContent.POST_TITLE);
			post.markAuthorWithdrawn(WithdrawnAuthorContent.POST_TITLE, WithdrawnAuthorContent.POST_BODY);
			postRepository.save(post);
			return;
		}
		postImageUploadRepository.findByAttachedPostId(postId).ifPresent(upload -> {
			s3Keys.add(upload.getObjectKey());
			postImageUploadRepository.delete(upload);
		});
		postRepository.delete(post);
	}

	private void scrubNotificationsForWithdrawnComment(long commentId) {
		notificationRepository.updateActorForReplyComment(
				commentId,
				WithdrawnAuthorContent.AUTHOR_DISPLAY_NAME);
	}

	private void collectUserObjectKeys(User user, List<String> s3Keys) {
		if (user.getProfileAvatarObjectKey() != null) {
			s3Keys.add(user.getProfileAvatarObjectKey());
		}
		if (user.getProfileBackgroundObjectKey() != null) {
			s3Keys.add(user.getProfileBackgroundObjectKey());
		}
	}

	private void collectPendingUploadPurges(long userId, List<ScheduledObjectPurge> scheduledPurges) {
		for (CommunityPostImageUpload upload : postImageUploadRepository.findByUser_Id(userId)) {
			if (!upload.isPending() || upload.getObjectKey() == null) {
				continue;
			}
			scheduledPurges.add(new ScheduledObjectPurge(upload.getObjectKey(), upload.getObjectPurgeAfter()));
		}
		for (UserProfileAvatarUpload upload : avatarUploadRepository.findByUser_Id(userId)) {
			if (!upload.isPending() || upload.getObjectKey() == null) {
				continue;
			}
			scheduledPurges.add(new ScheduledObjectPurge(upload.getObjectKey(), upload.getObjectPurgeAfter()));
		}
		for (UserProfileBackgroundUpload upload : backgroundUploadRepository.findByUser_Id(userId)) {
			if (!upload.isPending() || upload.getObjectKey() == null) {
				continue;
			}
			scheduledPurges.add(new ScheduledObjectPurge(upload.getObjectKey(), upload.getObjectPurgeAfter()));
		}
	}

	private void deletePendingUploadRows(long userId) {
		postImageUploadRepository.deleteByUser_Id(userId);
		avatarUploadRepository.deleteByUser_Id(userId);
		backgroundUploadRepository.deleteByUser_Id(userId);
	}

	private boolean hasOtherUserInReplySubtree(long rootCommentId, long userId) {
		List<Long> frontier = new ArrayList<>(List.of(rootCommentId));
		Set<Long> seen = new HashSet<>();
		while (!frontier.isEmpty()) {
			Long id = frontier.removeLast();
			if (!seen.add(id)) {
				continue;
			}
			for (CommunityPostComment child : commentRepository.findByParent_Id(id)) {
				if (child.isAuthorWithdrawn() || child.isDeleted()) {
					continue;
				}
				if (child.getAuthor() != null && child.getAuthor().getId() != userId) {
					return true;
				}
				frontier.add(child.getId());
			}
		}
		return false;
	}
}