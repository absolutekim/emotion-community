package com.kimbo.emotion_community_api.support;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Maven 테스트 실행 시 개발 DB(emotion_community)로의 연결을 차단하고
 * 테스트 전용 DB URL을 강제합니다.
 */
public class IsolatedTestDatabaseEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

	/** {@code maven-surefire-plugin} {@code environmentVariables}에서만 켜집니다 ({@code spring-boot:run} 오염 방지). */
	static final String ACTIVATION_PROPERTY = "EMOTION_COMMUNITY_ISOLATED_TEST_DB";

	private static final String BLOCKED_DB = "emotion_community";
	private static final String REQUIRED_TEST_DB = "emotion_community_test";
	private static final Pattern JDBC_DB_NAME = Pattern.compile("/([^/?]+)(?:\\?|$)");

	@Override
	public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
		if (!"true".equalsIgnoreCase(environment.getProperty(ACTIVATION_PROPERTY))) {
			return;
		}
		String testUrl = environment.getProperty(
				"TEST_DB_URL",
				"jdbc:mysql://localhost:3306/emotion_community_test");
		String testUser = environment.getProperty("TEST_DB_USERNAME", "emotion_test");
		String testPassword = environment.getProperty("TEST_DB_PASSWORD", "emotion_test");

		validateJdbcTarget(testUrl);

		Map<String, Object> forced = new HashMap<>();
		forced.put("spring.datasource.url", withUtcConnectionTimeZone(testUrl));
		forced.put("spring.datasource.username", testUser);
		forced.put("spring.datasource.password", testPassword);
		environment.getPropertySources().addFirst(new MapPropertySource("isolatedTestDatabase", forced));
	}

	static String withUtcConnectionTimeZone(String jdbcUrl) {
		if (jdbcUrl == null || jdbcUrl.isBlank()) {
			return jdbcUrl;
		}
		if (jdbcUrl.contains("connectionTimeZone=")) {
			return jdbcUrl;
		}
		String separator = jdbcUrl.contains("?") ? "&" : "?";
		return jdbcUrl + separator + "connectionTimeZone=UTC";
	}

	static void validateJdbcTarget(String jdbcUrl) {
		if (jdbcUrl == null || jdbcUrl.isBlank()) {
			throw fail(
					"TEST_DB_URL이 비어 있습니다. 테스트는 emotion_community_test 스키마만 사용할 수 있습니다.");
		}
		String dbName = extractDatabaseName(jdbcUrl);
		if (BLOCKED_DB.equalsIgnoreCase(dbName)) {
			throw fail("""
					테스트는 개발 DB「emotion_community」에 연결할 수 없습니다.
					TEST_DB_URL을 jdbc:mysql://localhost:3306/emotion_community_test 로 설정하세요.
					Windows 최초 설정은 backend/docs/test-mysql-windows.md 를 참고하세요.""")
					;
		}
		if (!REQUIRED_TEST_DB.equalsIgnoreCase(dbName)) {
			throw fail("""
					테스트 DB 이름이「%s」입니다. 허용 이름은「%s」뿐입니다.
					TEST_DB_URL을 확인하거나 test-mysql-windows.md 의 스크립트로 DB를 만드세요."""
					.formatted(dbName != null ? dbName : "(없음)", REQUIRED_TEST_DB));
		}
	}

	private static String extractDatabaseName(String jdbcUrl) {
		var matcher = JDBC_DB_NAME.matcher(jdbcUrl);
		return matcher.find() ? matcher.group(1) : null;
	}

	private static IllegalStateException fail(String message) {
		return new IllegalStateException(message);
	}

	@Override
	public int getOrder() {
		return Ordered.HIGHEST_PRECEDENCE;
	}
}