package com.kimbo.emotion_community_api.service;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.dao.CommunityPostCommentRepository;
import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.CommunityReplyNotificationRepository;
import com.kimbo.emotion_community_api.dto.CommunityReplyNotificationItem;
import com.kimbo.emotion_community_api.entity.CommunityPostComment;
import com.kimbo.emotion_community_api.entity.CommunityReplyNotification;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.NicknamePolicy;

@Service
public class CommunityReplyNotificationService {

	private final CommunityReplyNotificationRepository notificationRepository;
	private final CommunityPostRepository postRepository;
	private final CommunityPostCommentRepository commentRepository;

	public CommunityReplyNotificationService(
			CommunityReplyNotificationRepository notificationRepository,
			CommunityPostRepository postRepository,
			CommunityPostCommentRepository commentRepository) {
		this.notificationRepository = notificationRepository;
		this.postRepository = postRepository;
		this.commentRepository = commentRepository;
	}

	void createForReplyIfNeeded(CommunityPostComment parent, CommunityPostComment reply) {
		User parentAuthor = parent.getAuthor();
		User replyAuthor = reply.getAuthor();
		if (parentAuthor.getId() == replyAuthor.getId()) {
			return;
		}
		String actorName = NicknamePolicy.publicDisplayName(replyAuthor);
		String postTitle = reply.getPost().getTitle();
		long postId = reply.getPost().getId();
		notificationRepository.save(new CommunityReplyNotification(
				parentAuthor,
				reply,
				postId,
				actorName,
				postTitle,
				reply.getCreatedAt()));
	}

	@Transactional(readOnly = true)
	public List<CommunityReplyNotificationItem> listForRecipient(long recipientId) {
		return notificationRepository.findByRecipient_IdOrderByCreatedAtDescIdDesc(recipientId).stream()
				.map(this::toItem)
				.toList();
	}

	@Transactional
	public CommunityReplyNotificationItem markRead(long recipientId, long notificationId) {
		CommunityReplyNotification notification = notificationRepository
				.findByIdAndRecipient_Id(notificationId, recipientId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		notification.markRead(Instant.now());
		return toItem(notification);
	}

	private CommunityReplyNotificationItem toItem(CommunityReplyNotification notification) {
		NavigationTarget target = resolveNavigationTarget(notification);
		return new CommunityReplyNotificationItem(
				notification.getId(),
				notification.isRead(),
				notification.getActorDisplayName(),
				notification.getPostTitle(),
				notification.getCreatedAt(),
				target.navigable(),
				target.postId(),
				target.replyCommentId());
	}

	private NavigationTarget resolveNavigationTarget(CommunityReplyNotification notification) {
		Long replyId = notification.getReplyComment() == null
				? null
				: notification.getReplyComment().getId();
		Long postId = notification.getPostId();
		if (replyId == null || postId == null) {
			return NavigationTarget.unavailable();
		}
		if (!postRepository.existsById(postId)) {
			return NavigationTarget.unavailable();
		}
		if (!commentRepository.existsByIdAndDeletedFalseAndPost_Id(replyId, postId)) {
			return NavigationTarget.unavailable();
		}
		return new NavigationTarget(true, postId, replyId);
	}

	private record NavigationTarget(boolean navigable, Long postId, Long replyCommentId) {
		static NavigationTarget unavailable() {
			return new NavigationTarget(false, null, null);
		}
	}
}