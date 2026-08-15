package com.kimbo.emotion_community_api.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.dao.CommunityPostCommentRepository;
import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dto.MyCommunityCommentItem;
import com.kimbo.emotion_community_api.dto.MyCommunityPostItem;
import com.kimbo.emotion_community_api.entity.CommunityPost;
import com.kimbo.emotion_community_api.entity.CommunityPostComment;

@Service
public class CommunityMyActivityService {

	private static final int PREVIEW_MAX = 120;

	private final CommunityPostRepository communityPostRepository;
	private final CommunityPostCommentRepository communityPostCommentRepository;

	public CommunityMyActivityService(
			CommunityPostRepository communityPostRepository,
			CommunityPostCommentRepository communityPostCommentRepository) {
		this.communityPostRepository = communityPostRepository;
		this.communityPostCommentRepository = communityPostCommentRepository;
	}

	@Transactional(readOnly = true)
	public List<MyCommunityPostItem> listMyPosts(long userId) {
		return communityPostRepository.findByAuthor_IdOrderByCreatedAtDescIdDesc(userId).stream()
				.map(this::toPostItem)
				.toList();
	}

	@Transactional(readOnly = true)
	public List<MyCommunityCommentItem> listMyComments(long userId) {
		return communityPostCommentRepository.findVisibleByAuthorOrderByCreatedAtDescIdDesc(userId).stream()
				.map(this::toCommentItem)
				.toList();
	}

	private MyCommunityPostItem toPostItem(CommunityPost post) {
		return new MyCommunityPostItem(post.getId(), post.getTitle(), post.getCreatedAt());
	}

	private MyCommunityCommentItem toCommentItem(CommunityPostComment comment) {
		CommunityPost post = comment.getPost();
		return new MyCommunityCommentItem(
				comment.getId(),
				post.getId(),
				post.getTitle(),
				previewBody(comment.getBody()),
				comment.getCreatedAt());
	}

	private static String previewBody(String body) {
		if (body == null) {
			return "";
		}
		String trimmed = body.trim().replaceAll("\\s+", " ");
		if (trimmed.length() <= PREVIEW_MAX) {
			return trimmed;
		}
		return trimmed.substring(0, PREVIEW_MAX - 1) + "…";
	}
}