package com.kimbo.emotion_community_api.service;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;

class UserSessionInvalidationServiceTest {

	@Test
	void deletesIndexedSessionsForPrincipal() {
		@SuppressWarnings("unchecked")
		FindByIndexNameSessionRepository<Session> repository = mock(FindByIndexNameSessionRepository.class);
		@SuppressWarnings("unchecked")
		ObjectProvider<FindByIndexNameSessionRepository<? extends Session>> provider = mock(ObjectProvider.class);
		when(provider.getIfAvailable()).thenAnswer(invocation -> repository);

		Session sessionA = mock(Session.class);
		Session sessionB = mock(Session.class);
		when(sessionA.getId()).thenReturn("sess-a");
		when(sessionB.getId()).thenReturn("sess-b");
		when(repository.findByPrincipalName(anyString())).thenReturn(Map.of("sess-a", sessionA, "sess-b", sessionB));

		UserSessionInvalidationService service = new UserSessionInvalidationService(provider);
		service.invalidateAllSessionsForPrincipal("user@example", null);

		verify(repository).deleteById("sess-a");
		verify(repository).deleteById("sess-b");
	}

	@Test
	void skipsIndexDeletionWhenRepositoryUnavailable() {
		@SuppressWarnings("unchecked")
		ObjectProvider<FindByIndexNameSessionRepository<? extends Session>> provider = mock(ObjectProvider.class);
		when(provider.getIfAvailable()).thenReturn(null);

		UserSessionInvalidationService service = new UserSessionInvalidationService(provider);
		service.invalidateAllSessionsForPrincipal("user@example", null);

		verify(provider).getIfAvailable();
	}
}