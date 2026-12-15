package com.kimbo.emotion_community_api.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class PasswordChangeSessionInvalidationListener {

	private static final Logger log = LoggerFactory.getLogger(PasswordChangeSessionInvalidationListener.class);

	private final UserSessionInvalidationService userSessionInvalidationService;

	public PasswordChangeSessionInvalidationListener(UserSessionInvalidationService userSessionInvalidationService) {
		this.userSessionInvalidationService = userSessionInvalidationService;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void onPasswordChanged(PasswordChangedEvent event) {
		try {
			userSessionInvalidationService.invalidateAllSessionsForPrincipal(
					event.principalName(),
					event.currentServletSession());
		}
		catch (RuntimeException ex) {
			log.warn("Redis session cleanup failed after password change for principal={}", event.principalName(), ex);
		}
	}
}