package com.kimbo.emotion_community_api.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class UserWithdrawnSessionInvalidationListener {

	private static final Logger log = LoggerFactory.getLogger(UserWithdrawnSessionInvalidationListener.class);

	private final UserSessionInvalidationService userSessionInvalidationService;

	public UserWithdrawnSessionInvalidationListener(UserSessionInvalidationService userSessionInvalidationService) {
		this.userSessionInvalidationService = userSessionInvalidationService;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void onUserWithdrawn(UserWithdrawnEvent event) {
		try {
			userSessionInvalidationService.invalidateAllSessionsForPrincipal(
					event.principalName(),
					event.currentServletSession());
		}
		catch (RuntimeException ex) {
			log.warn("Session cleanup failed after user withdrawal for principal={}", event.principalName(), ex);
		}
	}
}