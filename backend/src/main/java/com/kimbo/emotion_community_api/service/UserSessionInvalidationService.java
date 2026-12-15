package com.kimbo.emotion_community_api.service;

import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpSession;

@Service
public class UserSessionInvalidationService {

	private final ObjectProvider<FindByIndexNameSessionRepository<? extends Session>> indexedSessionRepository;

	public UserSessionInvalidationService(
			ObjectProvider<FindByIndexNameSessionRepository<? extends Session>> indexedSessionRepository) {
		this.indexedSessionRepository = indexedSessionRepository;
	}

	public void invalidateAllSessionsForPrincipal(String principalName, HttpSession currentServletSession) {
		FindByIndexNameSessionRepository<? extends Session> repository = indexedSessionRepository.getIfAvailable();
		if (repository != null) {
			Map<String, ? extends Session> sessions = repository.findByPrincipalName(principalName);
			for (Session session : sessions.values()) {
				repository.deleteById(session.getId());
			}
		}
		if (currentServletSession != null) {
			try {
				currentServletSession.invalidate();
			}
			catch (IllegalStateException ignored) {
				// already invalidated
			}
		}
	}
}