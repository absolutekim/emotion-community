package com.kimbo.emotion_community_api.security;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.kimbo.emotion_community_api.dao.UserRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@Component
public class CredentialsVersionValidationFilter extends OncePerRequestFilter {

	private final UserRepository userRepository;

	public CredentialsVersionValidationFilter(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String path = request.getRequestURI();
		return path == null || !path.startsWith("/api/");
	}

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.isAuthenticated()
				&& authentication.getPrincipal() instanceof AppUserDetails principal) {
			HttpSession session = request.getSession(false);
			if (session != null) {
				Object sessionVersion = session.getAttribute(CredentialsVersionSessionAttributes.CREDENTIALS_VERSION);
				if (!(sessionVersion instanceof Number)) {
					invalidateSessionAndRespond(response, session);
					return;
				}
				long sessionVersionLong = ((Number) sessionVersion).longValue();
				var dbVersion = userRepository.findCredentialsVersionById(principal.getUser().getId());
				if (dbVersion.isEmpty() || sessionVersionLong != dbVersion.get().longValue()) {
					invalidateSessionAndRespond(response, session);
					return;
				}
			}
		}
		filterChain.doFilter(request, response);
	}

	private static void invalidateSessionAndRespond(HttpServletResponse response, HttpSession session) {
		try {
			session.invalidate();
		}
		catch (IllegalStateException ignored) {
			// ignore
		}
		SecurityContextHolder.clearContext();
		response.setStatus(HttpStatus.UNAUTHORIZED.value());
	}
}