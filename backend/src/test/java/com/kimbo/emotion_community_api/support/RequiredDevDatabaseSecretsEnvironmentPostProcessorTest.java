package com.kimbo.emotion_community_api.support;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class RequiredDevDatabaseSecretsEnvironmentPostProcessorTest {

	@Test
	void serverMainGuardFailsWhenProcessEnvMissingPassword() {
		assertThatThrownBy(DevDatabasePasswordGuard::requireForServerProcessStartup)
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("DB_PASSWORD")
				.hasMessageContaining("TEST_DB_PASSWORD");
	}

	@Test
	void skipsWhenDatasourceTargetsTestDatabase() {
		var env = new StandardEnvironment();
		env.getPropertySources().addFirst(new MapPropertySource("test", Map.of(
				"spring.datasource.url", "jdbc:mysql://localhost:3306/emotion_community_test")));

		assertThatCode(() -> DevDatabasePasswordGuard.requireForDevDatasource(env))
				.doesNotThrowAnyException();
	}

	@Test
	void failsWhenDevDatabaseAndPasswordMissing() {
		var env = new StandardEnvironment();
		env.getPropertySources().addFirst(new MapPropertySource("test", Map.of(
				"spring.datasource.url", "jdbc:mysql://localhost:3306/emotion_community")));

		assertThatThrownBy(() -> DevDatabasePasswordGuard.requireForDevDatasource(env))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("DB_PASSWORD")
				.hasMessageContaining("TEST_DB_PASSWORD");
	}

	@Test
	void allowsDevDatabaseWhenPasswordPresent() {
		var env = new StandardEnvironment();
		env.getPropertySources().addFirst(new MapPropertySource("test", Map.of(
				"spring.datasource.url", "jdbc:mysql://localhost:3306/emotion_community",
				"DB_PASSWORD", "secret-not-logged")));

		assertThatCode(() -> DevDatabasePasswordGuard.requireForDevDatasource(env))
				.doesNotThrowAnyException();
	}
}