package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.dao.CommunityPostCommentRepository;
import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.CreateCommunityPostCommentRequest;
import com.kimbo.emotion_community_api.entity.CommunityPost;
import com.kimbo.emotion_community_api.entity.CommunityPostComment;
import com.kimbo.emotion_community_api.entity.User;

@SpringBootTest
@Transactional
class CommunityMyActivityTest {

	@Autowired
	private CommunityMyActivityService communityMyActivityService;

	@Autowired
	private CommunityPostCommentService communityPostCommentService;

	@Autowired
	private CommunityPostRepository communityPostRepository;

	@Autowired
	private CommunityPostCommentRepository communityPostCommentRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private User userA;
	private User userB;
	private long postByA;

	@BeforeEach
	void setUp() {
		userA = userRepository.save(new User("my_activity_a", passwordEncoder.encode("password12")));
		userB = userRepository.save(new User("my_activity_b", passwordEncoder.encode("password12")));
		CommunityPost post = communityPostRepository.save(
				new CommunityPost(userA, "MY_ACTIVITY_POST_A", "post body"));
		postByA = post.getId();
	}

	@Test
	void userBSeesOnlyOwnPostsButCommentOnAPostInMyComments() {
		communityPostCommentService.create(
				userB.getId(),
				postByA,
				new CreateCommunityPostCommentRequest("B comment on A post", null));

		var postsA = communityMyActivityService.listMyPosts(userA.getId());
		var postsB = communityMyActivityService.listMyPosts(userB.getId());
		var commentsB = communityMyActivityService.listMyComments(userB.getId());

		assertThat(postsA).extracting(p -> p.title()).contains("MY_ACTIVITY_POST_A");
		assertThat(postsB).isEmpty();
		assertThat(commentsB).hasSize(1);
		assertThat(commentsB.get(0).postId()).isEqualTo(postByA);
		assertThat(commentsB.get(0).bodyPreview()).isEqualTo("B comment on A post");
	}

	@Test
	void softDeletedCommentsExcludedFromMyComments() {
		var created = communityPostCommentService.create(
				userB.getId(),
				postByA,
				new CreateCommunityPostCommentRequest("to delete", null));
		CommunityPostComment comment = communityPostCommentRepository.findById(created.id()).orElseThrow();
		comment.markDeleted();

		assertThat(communityMyActivityService.listMyComments(userB.getId())).isEmpty();
	}
}