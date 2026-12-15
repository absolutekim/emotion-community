package com.kimbo.emotion_community_api.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.kimbo.emotion_community_api.dao.S3PendingObjectDeleteRepository;
import com.kimbo.emotion_community_api.entity.S3PendingObjectDelete;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import com.kimbo.emotion_community_api.config.CommunityPostImageProperties;

@Service
public class S3ObjectDeleteQueueService {

	private static final Logger log = LoggerFactory.getLogger(S3ObjectDeleteQueueService.class);
	private static final Object AFTER_COMMIT_DELETE_KEYS = new Object();

	private final S3PendingObjectDeleteRepository pendingRepository;
	private final S3Client s3Client;
	private final CommunityPostImageProperties imageProperties;
	private final TransactionTemplate afterCommitDbTemplate;

	public S3ObjectDeleteQueueService(
			S3PendingObjectDeleteRepository pendingRepository,
			S3Client s3Client,
			CommunityPostImageProperties imageProperties,
			PlatformTransactionManager transactionManager) {
		this.pendingRepository = pendingRepository;
		this.s3Client = s3Client;
		this.imageProperties = imageProperties;
		this.afterCommitDbTemplate = new TransactionTemplate(transactionManager);
		this.afterCommitDbTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
	}

	@Transactional
	public void enqueueForDeleteAfterCommit(String objectKey) {
		if (objectKey == null || objectKey.isBlank()) {
			return;
		}
		if (pendingRepository.findByObjectKey(objectKey).isEmpty()) {
			pendingRepository.save(new S3PendingObjectDelete(objectKey));
		}
		registerAfterCommit(List.of(objectKey));
	}

	@Transactional
	public void enqueueAllForDeleteAfterCommit(Iterable<String> objectKeys) {
		List<String> keys = new ArrayList<>();
		for (String key : objectKeys) {
			if (key == null || key.isBlank()) {
				continue;
			}
			if (pendingRepository.findByObjectKey(key).isEmpty()) {
				pendingRepository.save(new S3PendingObjectDelete(key));
			}
			keys.add(key);
		}
		registerAfterCommit(keys);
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
		try {
			s3Client.deleteObject(DeleteObjectRequest.builder()
					.bucket(imageProperties.bucket())
					.key(objectKey)
					.build());
			afterCommitDbTemplate.executeWithoutResult(status -> pendingRepository.findByObjectKey(objectKey)
					.ifPresent(pendingRepository::delete));
		}
		catch (S3Exception ex) {
			log.warn("S3 delete failed for queued object; key={}", objectKey, ex);
			afterCommitDbTemplate.executeWithoutResult(status -> pendingRepository.findByObjectKey(objectKey)
					.ifPresent(row -> {
						row.recordFailedAttempt(ex.getMessage());
						pendingRepository.save(row);
					}));
		}
	}

	@Transactional
	public int retryPendingDeletions() {
		int removed = 0;
		for (S3PendingObjectDelete row : pendingRepository.findTop50ByOrderByCreatedAtAsc()) {
			try {
				s3Client.deleteObject(DeleteObjectRequest.builder()
						.bucket(imageProperties.bucket())
						.key(row.getObjectKey())
						.build());
				pendingRepository.delete(row);
				removed++;
			}
			catch (S3Exception ex) {
				row.recordFailedAttempt(ex.getMessage());
				pendingRepository.save(row);
				log.warn("S3 pending delete retry failed; key={}", row.getObjectKey());
			}
		}
		return removed;
	}
}