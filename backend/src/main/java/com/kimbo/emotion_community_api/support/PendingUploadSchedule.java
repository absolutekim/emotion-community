package com.kimbo.emotion_community_api.support;

import java.time.Clock;
import java.time.Instant;

import com.kimbo.emotion_community_api.config.CommunityPostImageProperties;
import com.kimbo.emotion_community_api.config.PendingUploadMaintenanceProperties;

public final class PendingUploadSchedule {

	private PendingUploadSchedule() {
	}

	public static Instant uploadExpiresAt(
			Instant createdAt,
			CommunityPostImageProperties imageProperties) {
		return createdAt.plus(imageProperties.presignPutDuration());
	}

	public static Instant uploadExpiresAt(
			Clock clock,
			CommunityPostImageProperties imageProperties) {
		return uploadExpiresAt(clock.instant(), imageProperties);
	}

	public static Instant objectPurgeAfter(
			Instant uploadExpiresAt,
			PendingUploadMaintenanceProperties maintenanceProperties) {
		return uploadExpiresAt.plus(maintenanceProperties.purgeGraceAfterPutExpiry());
	}
}