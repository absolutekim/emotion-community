package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.CreateCommunityPostCommentRequest;
import com.kimbo.emotion_community_api.dto.CreateCommunityPostRequest;
import com.kimbo.emotion_community_api.dto.SignupRequest;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.support.NicknamePolicy;
import com.kimbo.emotion_community_api.support.S3PresignTestSupport;

import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@SpringBootTest
@Transactional
class NicknamePublicDisplayTest {

	@Autowired
	private AuthService authService;

	@Autowired
	private CommunityPostService postService;

	@Autowired
	private CommunityPostCommentService commentService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private S3Presigner s3Presigner;

	@BeforeEach
	void stubS3() throws Exception {
		S3PresignTestSupport.stubListPublicPresign(s3Presigner);
	}

	@Test
	void signupNicknameAppearsOnPostAndComment() {
		var signedUp = authService.signup(
				new SignupRequest("nick_new_" + System.nanoTime(), "password12", " 가입 닉네임 "));
		assertThat(signedUp.nickname()).isEqualTo("가입 닉네임");

		var post = postService.create(signedUp.id(), new CreateCommunityPostRequest("t", "b", null));
		assertThat(post.authorDisplayName()).isEqualTo("가입 닉네임");
		assertThat(post.authorUserId()).isEqualTo(signedUp.id());

		var comment = commentService.create(signedUp.id(), post.id(), new CreateCommunityPostCommentRequest("hi"));
		assertThat(comment.authorDisplayName()).isEqualTo("가입 닉네임");
	}

	@Test
	void unsetNicknameShowsMemberAndLaterNicknameReflectsOnExistingPost() {
		User legacy = userRepository.save(new User("legacy_" + System.nanoTime(), passwordEncoder.encode("password12")));
		var post = postService.create(legacy.getId(), new CreateCommunityPostRequest("old", "body", null));
		assertThat(post.authorDisplayName()).isEqualTo(NicknamePolicy.PUBLIC_FALLBACK);

		legacy.setNickname("나중닉네임");
		userRepository.saveAndFlush(legacy);

		var listed = postService.listPublicByPageNumber(null, 1, 20, post.id()).items().stream()
				.filter(p -> p.id() == post.id()).findFirst().orElseThrow();
		assertThat(listed.authorDisplayName()).isEqualTo("나중닉네임");
		assertThat(listed.authorUserId()).isEqualTo(legacy.getId());
	}
}