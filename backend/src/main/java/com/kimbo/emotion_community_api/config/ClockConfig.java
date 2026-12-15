package com.kimbo.emotion_community_api.config;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({ S3DeleteRetryProperties.class, PendingUploadMaintenanceProperties.class })
public class ClockConfig {

	@Bean
	Clock systemClock() {
		return Clock.systemUTC();
	}
}