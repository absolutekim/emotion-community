package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.dao.CommunityPostCommentRepository;
import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.CreateCommunityPostCommentRequest;
import com.kimbo.emotion_community_api.entity.CommunityPost;
import com.kimbo.emotion_community_api.entity.User;

@SpringBootTest
@Transactional
class CommunityPostCommentReplyTest {

	@Autowired
	private CommunityPostCommentService commentService;

	@Autowired
	private CommunityPostRepository postRepository;

	@Autowired
	private CommunityPostCommentRepository commentRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private User userA;
	private User userB;
	private long postId;
	private long otherPostId;

	@BeforeEach
	void setUp() {
		userA = userRepository.save(new User("reply_user_a", passwordEncoder.encode("password12")));
		userB = userRepository.save(new User("reply_user_b", passwordEncoder.encode("password12")));
		postId = postRepository.save(new CommunityPost(userA, "post A", "body")).getId();
		otherPostId = postRepository.save(new CommunityPost(userB, "post B", "body")).getId();
	}

	@Test
	void nestedRepliesKeepParentLink() {
		var root = commentService.create(userA.getId(), postId, new CreateCommunityPostCommentRequest("root"));
		var reply = commentService.create(
				userB.getId(),
				postId,
				new CreateCommunityPostCommentRequest("to A", root.id()));
		var chain = commentService.create(
				userA.getId(),
				postId,
				new CreateCommunityPostCommentRequest("to B", reply.id()));

		assertThat(root.parentId()).isNull();
		assertThat(reply.parentId()).isEqualTo(root.id());
		assertThat(chain.parentId()).isEqualTo(reply.id());
	}

	@Test
	void cannotReplyToCommentOnAnotherPost() {
		var foreign = commentService.create(userB.getId(), otherPostId, new CreateCommunityPostCommentRequest("foreign"));

		assertThatThrownBy(() -> commentService.create(
				userA.getId(),
				postId,
				new CreateCommunityPostCommentRequest("bad", foreign.id())))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
				.isEqualTo(400);
	}

	@Test
	void softDeleteHidesContentButKeepsReplies() {
		var root = commentService.create(userA.getId(), postId, new CreateCommunityPostCommentRequest("root"));
		var child = commentService.create(
				userB.getId(),
				postId,
				new CreateCommunityPostCommentRequest("child", root.id()));

		commentService.delete(userA.getId(), root.id());

		assertThat(commentRepository.findById(root.id())).isPresent();
		var listed = commentService.listForPost(postId);
		var rootView = listed.stream().filter(c -> c.id() == root.id()).findFirst().orElseThrow();
		assertThat(rootView.deleted()).isTrue();
		assertThat(rootView.body()).isEqualTo("삭제된 댓글입니다");
		assertThat(rootView.authorDisplayName()).isEmpty();

		var childView = listed.stream().filter(c -> c.id() == child.id()).findFirst().orElseThrow();
		assertThat(childView.parentId()).isEqualTo(root.id());
		assertThat(childView.body()).isEqualTo("child");
	}

	@Test
	void canReplyToChildWhenParentWasSoftDeleted() {
		var root = commentService.create(userA.getId(), postId, new CreateCommunityPostCommentRequest("root"));
		var child = commentService.create(
				userB.getId(),
				postId,
				new CreateCommunityPostCommentRequest("child", root.id()));
		commentService.delete(userA.getId(), root.id());

		var deeper = commentService.create(
				userA.getId(),
				postId,
				new CreateCommunityPostCommentRequest("deeper", child.id()));
		assertThat(deeper.parentId()).isEqualTo(child.id());
	}

	@Test
	void cannotReplyToSoftDeletedComment() {
		var root = commentService.create(userA.getId(), postId, new CreateCommunityPostCommentRequest("root"));
		commentService.create(userB.getId(), postId, new CreateCommunityPostCommentRequest("child", root.id()));
		commentService.delete(userA.getId(), root.id());

		assertThatThrownBy(() -> commentService.create(
				userB.getId(),
				postId,
				new CreateCommunityPostCommentRequest("nope", root.id())))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
				.isEqualTo(400);
	}

	@Test
	void leafCommentHardDeleteRemovesFromDatabase() {
		var only = commentService.create(userB.getId(), postId, new CreateCommunityPostCommentRequest("solo"));
		commentService.delete(userB.getId(), only.id());
		assertThat(commentRepository.findById(only.id())).isEmpty();
	}
}