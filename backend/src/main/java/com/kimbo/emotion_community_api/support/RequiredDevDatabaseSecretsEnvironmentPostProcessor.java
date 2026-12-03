package com.kimbo.emotion_community_api.support;

import java.util.regex.Pattern;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * 개발/실행 DB({@code emotion_community}) 기동 시 {@code DB_PASSWORD} 누락을 조기에 차단합니다.
 * 테스트 실행({@code emotion_community_test})은 {@link IsolatedTestDatabaseEnvironmentPostProcessor}와
 * {@code TEST_DB_*} 변수를 그대로 사용합니다.
 */
public class RequiredDevDatabaseSecretsEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

	static final String TEST_DATABASE = "emotion_community_test";
	private static final Pattern JDBC_DB_NAME = Pattern.compile("/([^/?]+)(?:\\?|$)");

	@Override
	public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
		String jdbcUrl = environment.getProperty("spring.datasource.url",
				"jdbc:mysql://localhost:3306/emotion_community");
		String dbName = extractDatabaseName(jdbcUrl);
		if (dbName != null && TEST_DATABASE.equalsIgnoreCase(dbName)) {
			return;
		}
		if (!hasConfiguredPassword(environment)) {
			throw new IllegalStateException("""
					개발 DB 연결에는 DB_PASSWORD 환경 변수가 필요합니다.
					PowerShell 예: $env:DB_PASSWORD = '<your-mysql-password>'
					함께 설정: DB_URL, DB_USERNAME (README「기본 실행」 참고).
					백엔드 테스트(mvn test)는 TEST_DB_URL / TEST_DB_USERNAME / TEST_DB_PASSWORD 를 사용합니다."""
					);
		}
	}

	static boolean hasConfiguredPassword(ConfigurableEnvironment environment) {
		String fromEnv = environment.getProperty("DB_PASSWORD");
		if (fromEnv != null && !fromEnv.isBlank()) {
			return true;
		}
		String resolved = environment.getProperty("spring.datasource.password");
		return resolved != null && !resolved.isBlank() && !resolved.contains("${");
	}

	static String extractDatabaseName(String jdbcUrl) {
		if (jdbcUrl == null || jdbcUrl.isBlank()) {
			return null;
		}
		var matcher = JDBC_DB_NAME.matcher(jdbcUrl);
		return matcher.find() ? matcher.group(1) : null;
	}

	@Override
	public int getOrder() {
		return Ordered.HIGHEST_PRECEDENCE + 10;
	}
}