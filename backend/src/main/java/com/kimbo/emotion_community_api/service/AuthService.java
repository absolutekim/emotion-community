package com.kimbo.emotion_community_api.service;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.dto.ChangePasswordRequest;
import com.kimbo.emotion_community_api.dto.LoginRequest;
import com.kimbo.emotion_community_api.dto.SignupRequest;
import com.kimbo.emotion_community_api.dto.UpdateNicknameRequest;
import com.kimbo.emotion_community_api.dto.UpdateTodayEmotionPublicRequest;
import com.kimbo.emotion_community_api.dto.UserResponse;
import com.kimbo.emotion_community_api.security.CredentialsVersionSessionAttributes;
import com.kimbo.emotion_community_api.support.NicknamePolicy;
import com.kimbo.emotion_community_api.support.PasswordChangeRateLimiter;
import com.kimbo.emotion_community_api.support.PasswordPolicy;
import com.kimbo.emotion_community_api.entity.User;
import com.kimbo.emotion_community_api.exception.DuplicateLoginIdException;
import com.kimbo.emotion_community_api.security.AppUserDetails;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Service
public class AuthService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final AuthenticationManager authenticationManager;
	private final SecurityContextRepository securityContextRepository;
	private final UserProfileAvatarDisplayService userProfileAvatarDisplayService;
	private final UserProfileBackgroundDisplayService userProfileBackgroundDisplayService;
	private final PasswordChangeRateLimiter passwordChangeRateLimiter;
	private final ApplicationEventPublisher applicationEventPublisher;

	public AuthService(
			UserRepository userRepository,
			PasswordEncoder passwordEncoder,
			AuthenticationManager authenticationManager,
			SecurityContextRepository securityContextRepository,
			UserProfileAvatarDisplayService userProfileAvatarDisplayService,
			UserProfileBackgroundDisplayService userProfileBackgroundDisplayService,
			PasswordChangeRateLimiter passwordChangeRateLimiter,
			ApplicationEventPublisher applicationEventPublisher) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.authenticationManager = authenticationManager;
		this.securityContextRepository = securityContextRepository;
		this.userProfileAvatarDisplayService = userProfileAvatarDisplayService;
		this.userProfileBackgroundDisplayService = userProfileBackgroundDisplayService;
		this.passwordChangeRateLimiter = passwordChangeRateLimiter;
		this.applicationEventPublisher = applicationEventPublisher;
	}

	@Transactional
	public UserResponse signup(SignupRequest request) {
		String loginId = request.loginId().trim();
		if (userRepository.existsByLoginId(loginId)) {
			throw new DuplicateLoginIdException();
		}

		PasswordPolicy.validateNewPassword(request.password());
		String nickname = NicknamePolicy.normalizeAndValidate(request.nickname());
		User user = new User(loginId, passwordEncoder.encode(request.password()));
		user.setNickname(nickname);
		try {
			user = userRepository.save(user);
		}
		catch (DataIntegrityViolationException ex) {
			throw new DuplicateLoginIdException();
		}
		return toUserResponse(user);
	}

	public UserResponse login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
		try {
			Authentication authentication = authenticationManager.authenticate(
					UsernamePasswordAuthenticationToken.unauthenticated(
							request.loginId().trim(),
							request.password()));

			SecurityContext context = SecurityContextHolder.createEmptyContext();
			context.setAuthentication(authentication);
			SecurityContextHolder.setContext(context);
			securityContextRepository.saveContext(context, httpRequest, httpResponse);
			httpRequest.changeSessionId();

			AppUserDetails principal = (AppUserDetails) authentication.getPrincipal();
			User user = userRepository.findById(principal.getUser().getId()).orElseThrow();
			bindCredentialsVersionToSession(httpRequest, user.getCredentialsVersion());
			return toUserResponse(user);
		}
		catch (BadCredentialsException ex) {
			throw new BadCredentialsException("Invalid login id or password", ex);
		}
	}

	public UserResponse currentUser() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()
				|| !(authentication.getPrincipal() instanceof AppUserDetails principal)) {
			throw new BadCredentialsException("Not authenticated");
		}
		User user = principal.getUser();
		return toUserResponse(userRepository.findById(user.getId()).orElse(user));
	}

	@Transactional
	public UserResponse updateNickname(UpdateNicknameRequest request) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()
				|| !(authentication.getPrincipal() instanceof AppUserDetails principal)) {
			throw new BadCredentialsException("Not authenticated");
		}
		User user = userRepository.findById(principal.getUser().getId())
				.orElseThrow(() -> new BadCredentialsException("Not authenticated"));
		user.setNickname(NicknamePolicy.normalizeAndValidate(request.nickname()));
		return toUserResponse(user);
	}

	@Transactional
	public void changePassword(ChangePasswordRequest request, HttpServletRequest httpRequest) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()
				|| !(authentication.getPrincipal() instanceof AppUserDetails principal)) {
			throw new BadCredentialsException("Not authenticated");
		}
		long userId = principal.getUser().getId();
		passwordChangeRateLimiter.assertAllowed(userId);

		if (request.newPassword() == null || request.confirmPassword() == null
				|| request.currentPassword() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "비밀번호를 입력해 주세요.");
		}
		if (!request.newPassword().equals(request.confirmPassword())) {
			passwordChangeRateLimiter.recordFailure(userId);
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "새 비밀번호가 일치하지 않습니다.");
		}
		try {
			PasswordPolicy.validateNewPassword(request.newPassword());
		}
		catch (ResponseStatusException ex) {
			passwordChangeRateLimiter.recordFailure(userId);
			throw ex;
		}
		if (request.currentPassword().equals(request.newPassword())) {
			passwordChangeRateLimiter.recordFailure(userId);
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "새 비밀번호는 현재 비밀번호와 다르게 설정해 주세요.");
		}

		User user = userRepository.findByIdForUpdate(userId)
				.orElseThrow(() -> new BadCredentialsException("Not authenticated"));

		if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
			passwordChangeRateLimiter.recordFailure(userId);
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "현재 비밀번호가 올바르지 않습니다.");
		}

		user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
		user.bumpCredentialsVersion();
		userRepository.saveAndFlush(user);

		passwordChangeRateLimiter.resetFailures(userId);

		var session = httpRequest.getSession(false);
		String principalName = principal.getUsername();
		applicationEventPublisher.publishEvent(new PasswordChangedEvent(principalName, session));
		SecurityContextHolder.clearContext();
	}

	@Transactional
	public UserResponse updateTodayEmotionPublic(UpdateTodayEmotionPublicRequest request) {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()
				|| !(authentication.getPrincipal() instanceof AppUserDetails principal)) {
			throw new BadCredentialsException("Not authenticated");
		}
		User user = userRepository.findById(principal.getUser().getId())
				.orElseThrow(() -> new BadCredentialsException("Not authenticated"));
		user.setTodayEmotionPublic(request.enabled());
		return toUserResponse(user);
	}

	private void bindCredentialsVersionToSession(HttpServletRequest httpRequest, long credentialsVersion) {
		httpRequest.getSession(true).setAttribute(
				CredentialsVersionSessionAttributes.CREDENTIALS_VERSION,
				credentialsVersion);
	}

	private UserResponse toUserResponse(User user) {
		User resolved = userRepository.findById(user.getId()).orElse(user);
		return new UserResponse(
				resolved.getId(),
				resolved.getLoginId(),
				resolved.getNickname(),
				resolved.isTodayEmotionPublic(),
				userProfileAvatarDisplayService.avatarViewUrlForUser(resolved),
				userProfileBackgroundDisplayService.backgroundViewUrlForUser(resolved));
	}
}