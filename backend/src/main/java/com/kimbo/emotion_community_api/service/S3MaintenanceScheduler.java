package com.kimbo.emotion_community_api.service;

import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.kimbo.emotion_community_api.config.PendingUploadMaintenanceProperties;
import com.kimbo.emotion_community_api.config.S3DeleteRetryProperties;

@Component
@ConditionalOnProperty(prefix = "emotion.s3-maintenance", name = "scheduling-enabled", havingValue = "true", matchIfMissing = true)
public class S3MaintenanceScheduler {

	private static final Logger log = LoggerFactory.getLogger(S3MaintenanceScheduler.class);

	private final S3ObjectDeleteQueueService deleteQueueService;
	private final ExpiredPendingUploadCleanupService expiredPendingUploadCleanupService;
	private final S3DeleteRetryProperties deleteRetryProperties;
	private final PendingUploadMaintenanceProperties pendingUploadProperties;
	private final AtomicBoolean deleteRetryRunning = new AtomicBoolean();
	private final AtomicBoolean pendingCleanupRunning = new AtomicBoolean();

	public S3MaintenanceScheduler(
			S3ObjectDeleteQueueService deleteQueueService,
			ExpiredPendingUploadCleanupService expiredPendingUploadCleanupService,
			S3DeleteRetryProperties deleteRetryProperties,
			PendingUploadMaintenanceProperties pendingUploadProperties) {
		this.deleteQueueService = deleteQueueService;
		this.expiredPendingUploadCleanupService = expiredPendingUploadCleanupService;
		this.deleteRetryProperties = deleteRetryProperties;
		this.pendingUploadProperties = pendingUploadProperties;
	}

	@Scheduled(fixedDelayString = "${emotion.s3-delete-retry.fixed-delay:60s}")
	public void retryS3Deletes() {
		if (!deleteRetryRunning.compareAndSet(false, true)) {
			log.debug("S3 delete retry skipped; previous run still active");
			return;
		}
		try {
			int removed = deleteQueueService.retryPendingDeletions();
			if (removed > 0) {
				log.info("S3 delete retry removed {} queued object(s)", removed);
			}
		}
		catch (RuntimeException ex) {
			log.warn("S3 delete retry job failed", ex);
		}
		finally {
			deleteRetryRunning.set(false);
		}
	}

	@Scheduled(fixedDelayString = "${emotion.pending-upload.cleanup-fixed-delay:5m}")
	public void cleanupExpiredPendingUploads() {
		if (!pendingUploadProperties.schedulingEnabled()) {
			return;
		}
		if (!pendingCleanupRunning.compareAndSet(false, true)) {
			log.debug("Pending upload cleanup skipped; previous run still active");
			return;
		}
		try {
			int removed = expiredPendingUploadCleanupService.cleanupExpiredPendingUploads();
			if (removed > 0) {
				log.info("Queued {} expired pending upload(s) for object purge", removed);
			}
		}
		catch (RuntimeException ex) {
			log.warn("Pending upload cleanup job failed", ex);
		}
		finally {
			pendingCleanupRunning.set(false);
		}
	}
}