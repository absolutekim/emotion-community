package com.kimbo.emotion_community_api.support;

import java.sql.SQLException;

import javax.sql.DataSource;

import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * 테스트 컨텍스트 기동 직전 DB 연결을 검증합니다.
 */
@Component
@Profile("test")
class TestDataSourceConnectionChecker {

	private final DataSource dataSource;
	private final Environment environment;

	TestDataSourceConnectionChecker(DataSource dataSource, Environment environment) {
		this.dataSource = dataSource;
		this.environment = environment;
	}

	@EventListener(ApplicationStartedEvent.class)
	void verifyTestDatabaseReachable() {
		try (var connection = dataSource.getConnection()) {
			if (!connection.isValid(5)) {
				throw connectionFailed(new SQLException("Connection.isValid(5) returned false"));
			}
		} catch (SQLException ex) {
			throw connectionFailed(ex);
		}
	}

	private IllegalStateException connectionFailed(SQLException cause) {
		String url = environment.getProperty("spring.datasource.url");
		String user = environment.getProperty("spring.datasource.username");
		return new IllegalStateException(
				"""
				테스트 MySQL에 연결하지 못했습니다 (url=%s, user=%s).
				1) MySQL 서비스가 실행 중인지 확인하세요.
				2) emotion_community_test DB와 emotion_test 계정을 만드세요.
				   자세한 명령: backend/docs/test-mysql-windows.md
				3) 필요 시 TEST_DB_URL / TEST_DB_USERNAME / TEST_DB_PASSWORD 를 설정하세요."""
						.formatted(url, user),
				cause);
	}
}