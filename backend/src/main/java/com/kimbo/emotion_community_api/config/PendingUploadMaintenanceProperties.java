package com.kimbo.emotion_community_api.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "emotion.pending-upload")
public record PendingUploadMaintenanceProperties(
		Boolean schedulingEnabled,
		Duration cleanupFixedDelay,
		int cleanupBatchSize,
		Duration purgeGraceAfterPutExpiry) {

	public PendingUploadMaintenanceProperties {
		if (schedulingEnabled == null) {
			schedulingEnabled = true;
		}
		if (cleanupFixedDelay == null || cleanupFixedDelay.isNegative() || cleanupFixedDelay.isZero()) {
			cleanupFixedDelay = Duration.ofMinutes(5);
		}
		if (cleanupBatchSize <= 0) {
			cleanupBatchSize = 100;
		}
		if (purgeGraceAfterPutExpiry == null || purgeGraceAfterPutExpiry.isNegative()) {
			purgeGraceAfterPutExpiry = Duration.ofMinutes(5);
		}
	}
}