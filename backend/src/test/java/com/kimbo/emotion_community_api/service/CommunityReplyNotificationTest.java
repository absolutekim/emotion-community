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

import com.kimbo.emotion_community_api.dao.CommunityPostRepository;
import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.CreateCommunityPostCommentRequest;
import com.kimbo.emotion_community_api.entity.CommunityPost;
import com.kimbo.emotion_community_api.entity.User;

@SpringBootTest
@Transactional
class CommunityReplyNotificationTest {

	@Autowired
	private CommunityPostCommentService commentService;

	@Autowired
	private CommunityReplyNotificationService notificationService;

	@Autowired
	private CommunityPostRepository postRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private User userA;
	private User userB;
	private User userC;
	private long postId;

	@BeforeEach
	void setUp() {
		userA = userRepository.save(new User("notif_user_a", passwordEncoder.encode("password12")));
		userB = userRepository.save(new User("notif_user_b", passwordEncoder.encode("password12")));
		userC = userRepository.save(new User("notif_user_c", passwordEncoder.encode("password12")));
		postId = postRepository.save(new CommunityPost(userA, "NOTIF_POST", "body")).getId();
	}

	@Test
	void replyNotifiesDirectParentAuthor() {
		var root = commentService.create(userA.getId(), postId, new CreateCommunityPostCommentRequest("root"));
		commentService.create(userB.getId(), postId, new CreateCommunityPostCommentRequest("reply", root.id()));

		var forA = notificationService.listForRecipient(userA.getId());
		assertThat(forA).hasSize(1);
		assertThat(forA.get(0).read()).isFalse();
		assertThat(forA.get(0).postTitle()).isEqualTo("NOTIF_POST");
		assertThat(forA.get(0).navigable()).isTrue();
		assertThat(notificationService.listForRecipient(userB.getId())).isEmpty();
	}

	@Test
	void nestedReplyNotifiesImmediateParentNotRootAuthor() {
		var root = commentService.create(userA.getId(), postId, new CreateCommunityPostCommentRequest("root"));
		var mid = commentService.create(userB.getId(), postId, new CreateCommunityPostCommentRequest("mid", root.id()));
		commentService.create(userC.getId(), postId, new CreateCommunityPostCommentRequest("deep", mid.id()));

		assertThat(notificationService.listForRecipient(userA.getId())).hasSize(1);
		assertThat(notificationService.listForRecipient(userB.getId())).hasSize(1);
		assertThat(notificationService.listForRecipient(userC.getId())).isEmpty();
	}

	@Test
	void selfReplyCreatesNoNotification() {
		var root = commentService.create(userA.getId(), postId, new CreateCommunityPostCommentRequest("root"));
		commentService.create(userA.getId(), postId, new CreateCommunityPostCommentRequest("self", root.id()));
		assertThat(notificationService.listForRecipient(userA.getId())).isEmpty();
		assertThat(notificationService.listForRecipient(userB.getId())).isEmpty();
		assertThat(notificationService.listForRecipient(userC.getId())).isEmpty();
	}

	@Test
	void topLevelCommentCreatesNoNotification() {
		commentService.create(userB.getId(), postId, new CreateCommunityPostCommentRequest("only"));
		assertThat(notificationService.listForRecipient(userA.getId())).isEmpty();
		assertThat(notificationService.listForRecipient(userB.getId())).isEmpty();
		assertThat(notificationService.listForRecipient(userC.getId())).isEmpty();
	}

	@Test
	void cannotMarkAnotherUsersNotificationRead() {
		var root = commentService.create(userA.getId(), postId, new CreateCommunityPostCommentRequest("root"));
		commentService.create(userB.getId(), postId, new CreateCommunityPostCommentRequest("reply", root.id()));
		long notificationId = notificationService.listForRecipient(userA.getId()).get(0).id();

		assertThatThrownBy(() -> notificationService.markRead(userB.getId(), notificationId))
				.isInstanceOf(ResponseStatusException.class)
				.extracting(ex -> ((ResponseStatusException) ex).getStatusCode().value())
				.isEqualTo(404);
	}

	@Test
	void markReadUpdatesState() {
		var root = commentService.create(userA.getId(), postId, new CreateCommunityPostCommentRequest("root"));
		commentService.create(userB.getId(), postId, new CreateCommunityPostCommentRequest("reply", root.id()));
		long notificationId = notificationService.listForRecipient(userA.getId()).get(0).id();

		var updated = notificationService.markRead(userA.getId(), notificationId);
		assertThat(updated.read()).isTrue();
		assertThat(notificationService.listForRecipient(userA.getId()).get(0).read()).isTrue();
	}
}