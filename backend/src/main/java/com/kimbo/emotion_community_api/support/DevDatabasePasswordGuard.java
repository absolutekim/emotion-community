package com.kimbo.emotion_community_api.support;

import java.util.regex.Pattern;

import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Environment;

/**
 * 개발 DB({@code emotion_community}) 기동 시 {@code DB_PASSWORD}를 요구합니다.
 * 메시지에는 환경 변수 이름만 포함하며 비밀번호 값은 출력하지 않습니다.
 */
public final class DevDatabasePasswordGuard {

	static final String MISSING_PASSWORD_MESSAGE = """
			개발 DB 연결에는 DB_PASSWORD 환경 변수가 필요합니다.
			PowerShell 예: $env:DB_PASSWORD = '<your-mysql-password>'
			함께 설정: DB_URL, DB_USERNAME (README「기본 실행」 참고).
			백엔드 테스트(mvn test)는 TEST_DB_URL / TEST_DB_USERNAME / TEST_DB_PASSWORD 를 사용합니다.""";

	private static final String TEST_DATABASE = "emotion_community_test";
	private static final Pattern JDBC_DB_NAME = Pattern.compile("/([^/?]+)(?:\\?|$)");

	private DevDatabasePasswordGuard() {
	}

	/** {@link com.kimbo.emotion_community_api.EmotionCommunityApiApplication#main} 등 실제 서버 기동용. */
	public static void requireForServerProcessStartup() {
		String password = System.getenv("DB_PASSWORD");
		if (password != null && !password.isBlank()) {
			return;
		}
		throw new IllegalStateException(MISSING_PASSWORD_MESSAGE);
	}

	public static void requireForDevDatasource(Environment environment) {
		if (environment == null) {
			requireForServerProcessStartup();
			return;
		}
		String jdbcUrl = environment.getProperty("spring.datasource.url",
				"jdbc:mysql://localhost:3306/emotion_community");
		String dbName = extractDatabaseName(jdbcUrl);
		if (dbName != null && TEST_DATABASE.equalsIgnoreCase(dbName)) {
			return;
		}
		if (!hasConfiguredPassword(environment)) {
			throw new IllegalStateException(MISSING_PASSWORD_MESSAGE);
		}
	}

	static boolean hasConfiguredPassword(Environment environment) {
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
}