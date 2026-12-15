package com.kimbo.emotion_community_api.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.dao.CommunityPostRecommendRepository;
import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;

@Service
public class CommunityPostRecommendService {

	private final CommunityPostRecommendRepository communityPostRecommendRepository;
	private final CommunityPostRepository communityPostRepository;
	private final UserRepository userRepository;

	public CommunityPostRecommendService(
			CommunityPostRecommendRepository communityPostRecommendRepository,
			CommunityPostRepository communityPostRepository,
			UserRepository userRepository) {
		this.communityPostRecommendRepository = communityPostRecommendRepository;
		this.communityPostRepository = communityPostRepository;
		this.userRepository = userRepository;
	}

	@Transactional
	public void recommend(long userId, long postId) {
		var post = communityPostRepository.findById(postId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (post.isAuthorWithdrawn()) {
			throw new ResponseStatusException(HttpStatus.GONE, "삭제된 게시글입니다.");
		}
		if (communityPostRecommendRepository.existsByPost_IdAndUser_Id(postId, userId)) {
			return;
		}
		if (!userRepository.existsById(userId)) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		}
		communityPostRecommendRepository.insertIgnore(postId, userId);
	}

	@Transactional
	public void cancelRecommend(long userId, long postId) {
		var post = communityPostRepository.findById(postId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (post.isAuthorWithdrawn()) {
			throw new ResponseStatusException(HttpStatus.GONE, "삭제된 게시글입니다.");
		}
		communityPostRecommendRepository.deleteByPost_IdAndUser_Id(postId, userId);
	}
}