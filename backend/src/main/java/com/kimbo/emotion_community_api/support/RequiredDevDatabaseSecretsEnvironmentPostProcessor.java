package com.kimbo.emotion_community_api.support;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * 설정 파일 로드 후 개발 DB 기동 시 비밀번호를 한 번 더 검사합니다 ({@code java -jar} 등).
 * {@code spring-boot:run}은 {@link DevDatabasePasswordGuard#requireForServerProcessStartup()}로 먼저 검사합니다.
 */
public class RequiredDevDatabaseSecretsEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

	@Override
	public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
		DevDatabasePasswordGuard.requireForDevDatasource(environment);
	}

	@Override
	public int getOrder() {
		return Ordered.LOWEST_PRECEDENCE;
	}
}