package com.kimbo.emotion_community_api.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.kimbo.emotion_community_api.config.CommunityPostImageProperties;
import com.kimbo.emotion_community_api.config.S3DeleteRetryProperties;
import com.kimbo.emotion_community_api.dao.S3PendingObjectDeleteRepository;
import com.kimbo.emotion_community_api.entity.S3PendingObjectDelete;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Service
public class S3ObjectDeleteQueueService {

	private static final Logger log = LoggerFactory.getLogger(S3ObjectDeleteQueueService.class);
	private static final Object AFTER_COMMIT_DELETE_KEYS = new Object();

	private final S3PendingObjectDeleteRepository pendingRepository;
	private final S3Client s3Client;
	private final CommunityPostImageProperties imageProperties;
	private final S3DeleteRetryProperties retryProperties;
	private final Clock clock;
	private final TransactionTemplate afterCommitDbTemplate;

	public S3ObjectDeleteQueueService(
			S3PendingObjectDeleteRepository pendingRepository,
			S3Client s3Client,
			CommunityPostImageProperties imageProperties,
			S3DeleteRetryProperties retryProperties,
			Clock clock,
			PlatformTransactionManager transactionManager) {
		this.pendingRepository = pendingRepository;
		this.s3Client = s3Client;
		this.imageProperties = imageProperties;
		this.retryProperties = retryProperties;
		this.clock = clock;
		this.afterCommitDbTemplate = new TransactionTemplate(transactionManager);
		this.afterCommitDbTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
	}

	@Transactional
	public void enqueueForDeleteAfterCommit(String objectKey) {
		enqueueScheduledPurgeAfterCommit(objectKey, clock.instant());
	}

	@Transactional
	public void enqueueScheduledPurgeAfterCommit(String objectKey, Instant notBefore) {
		if (objectKey == null || objectKey.isBlank()) {
			return;
		}
		upsertQueueRow(objectKey, notBefore);
		registerAfterCommit(List.of(objectKey));
	}

	@Transactional
	public void enqueueAllForDeleteAfterCommit(Iterable<String> objectKeys) {
		enqueueAllScheduledPurgesAfterCommit(objectKeys, clock.instant());
	}

	@Transactional
	public void enqueueAllScheduledPurgesAfterCommit(Iterable<String> objectKeys, Instant notBefore) {
		List<String> keys = new ArrayList<>();
		Instant schedule = notBefore == null ? clock.instant() : notBefore;
		for (String key : objectKeys) {
			if (key == null || key.isBlank()) {
				continue;
			}
			upsertQueueRow(key, schedule);
			keys.add(key);
		}
		registerAfterCommit(keys);
	}

	@Transactional
	public void enqueueScheduledPurgesAfterCommit(Iterable<ScheduledObjectPurge> purges) {
		List<String> keys = new ArrayList<>();
		for (ScheduledObjectPurge purge : purges) {
			if (purge == null || purge.objectKey() == null || purge.objectKey().isBlank()) {
				continue;
			}
			upsertQueueRow(purge.objectKey(), purge.notBefore());
			keys.add(purge.objectKey());
		}
		registerAfterCommit(keys);
	}

	private void upsertQueueRow(String objectKey, Instant notBefore) {
		Instant schedule = notBefore == null ? clock.instant() : notBefore;
		pendingRepository.findByObjectKey(objectKey).ifPresentOrElse(existing -> {
			if (existing.getNextAttemptAt().isAfter(schedule)) {
				existing.scheduleNextAttempt(schedule);
				pendingRepository.save(existing);
			}
		}, () -> pendingRepository.save(new S3PendingObjectDelete(objectKey, schedule)));
	}

	private void registerAfterCommit(List<String> keys) {
		if (keys.isEmpty()) {
			return;
		}
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			keys.stream().distinct().forEach(this::deleteFromS3Safe);
			return;
		}
		@SuppressWarnings("unchecked")
		Set<String> pending = (Set<String>) TransactionSynchronizationManager.getResource(AFTER_COMMIT_DELETE_KEYS);
		if (pending == null) {
			pending = new HashSet<>();
			TransactionSynchronizationManager.bindResource(AFTER_COMMIT_DELETE_KEYS, pending);
			Set<String> keysToDelete = pending;
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					keysToDelete.forEach(S3ObjectDeleteQueueService.this::deleteFromS3Safe);
				}

				@Override
				public void afterCompletion(int status) {
					TransactionSynchronizationManager.unbindResourceIfPossible(AFTER_COMMIT_DELETE_KEYS);
				}
			});
		}
		pending.addAll(keys);
	}

	void deleteFromS3Safe(String objectKey) {
		if (shouldDeferDelete(objectKey)) {
			return;
		}
		attemptS3Delete(objectKey);
	}

	private boolean shouldDeferDelete(String objectKey) {
		return pendingRepository.findByObjectKey(objectKey)
				.map(row -> row.getNextAttemptAt().isAfter(clock.instant()))
				.orElse(false);
	}

	private void attemptS3Delete(String objectKey) {
		try {
			s3Client.deleteObject(DeleteObjectRequest.builder()
					.bucket(imageProperties.bucket())
					.key(objectKey)
					.build());
			afterCommitDbTemplate.executeWithoutResult(status -> pendingRepository.findByObjectKey(objectKey)
					.ifPresent(pendingRepository::delete));
		}
		catch (S3Exception ex) {
			if (isObjectAlreadyGone(ex)) {
				afterCommitDbTemplate.executeWithoutResult(status -> pendingRepository.findByObjectKey(objectKey)
						.ifPresent(pendingRepository::delete));
				return;
			}
			log.warn("S3 delete failed for queued object; key={}", objectKey);
			afterCommitDbTemplate.executeWithoutResult(status -> pendingRepository.findByObjectKey(objectKey)
					.ifPresent(row -> {
						row.recordFailedAttempt(sanitizeError(ex), computeNextBackoff(row.getAttemptCount() + 1));
						pendingRepository.save(row);
					}));
		}
	}

	public int retryPendingDeletions() {
		Instant now = clock.instant();
		List<S3PendingObjectDelete> batch = pendingRepository
				.findByNextAttemptAtLessThanEqualOrderByNextAttemptAtAscIdAsc(
						now,
						PageRequest.of(0, retryProperties.batchSize()));
		int removed = 0;
		for (S3PendingObjectDelete row : batch) {
			if (row.getNextAttemptAt().isAfter(now)) {
				continue;
			}
			String key = row.getObjectKey();
			try {
				s3Client.deleteObject(DeleteObjectRequest.builder()
						.bucket(imageProperties.bucket())
						.key(key)
						.build());
				afterCommitDbTemplate.executeWithoutResult(
						status -> pendingRepository.findByObjectKey(key).ifPresent(pendingRepository::delete));
				removed++;
			}
			catch (S3Exception ex) {
				if (isObjectAlreadyGone(ex)) {
					afterCommitDbTemplate.executeWithoutResult(
							status -> pendingRepository.findByObjectKey(key).ifPresent(pendingRepository::delete));
					removed++;
					continue;
				}
				log.warn("S3 pending delete retry failed; key={}", key);
				afterCommitDbTemplate.executeWithoutResult(status -> pendingRepository.findByObjectKey(key)
						.ifPresent(pending -> {
							pending.recordFailedAttempt(sanitizeError(ex), computeNextBackoff(pending.getAttemptCount() + 1));
							pendingRepository.save(pending);
						}));
			}
		}
		return removed;
	}

	private Instant computeNextBackoff(int attemptCountAfterFailure) {
		int exponent = Math.min(Math.max(attemptCountAfterFailure - 1, 0), 10);
		long multiplier = 1L << exponent;
		Duration delay = retryProperties.initialBackoff().multipliedBy(multiplier);
		if (delay.compareTo(retryProperties.maxBackoff()) > 0) {
			delay = retryProperties.maxBackoff();
		}
		return clock.instant().plus(delay);
	}

	private static boolean isObjectAlreadyGone(S3Exception ex) {
		if (ex.awsErrorDetails() == null) {
			return false;
		}
		String code = ex.awsErrorDetails().errorCode();
		return "NoSuchKey".equals(code) || "404".equals(code);
	}

	private static String sanitizeError(S3Exception ex) {
		if (ex.awsErrorDetails() != null && ex.awsErrorDetails().errorCode() != null) {
			return ex.awsErrorDetails().errorCode();
		}
		return "S3Exception";
	}

	public record ScheduledObjectPurge(String objectKey, Instant notBefore) {
	}
}