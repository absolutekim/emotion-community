package com.kimbo.emotion_community_api.support;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class IsolatedTestDatabaseEnvironmentPostProcessorTest {

	@Test
	void allowsTestDatabaseName() {
		assertThatCode(() -> IsolatedTestDatabaseEnvironmentPostProcessor.validateJdbcTarget(
				"jdbc:mysql://localhost:3306/emotion_community_test"))
				.doesNotThrowAnyException();
	}

	@Test
	void blocksDevelopmentDatabaseName() {
		assertThatThrownBy(() -> IsolatedTestDatabaseEnvironmentPostProcessor.validateJdbcTarget(
				"jdbc:mysql://localhost:3306/emotion_community"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("emotion_community");
	}
}