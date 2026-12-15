package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.kimbo.emotion_community_api.dao.S3PendingObjectDeleteRepository;

import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

@SpringBootTest(properties = { "spring.session.store-type=none" })
class S3ObjectDeleteQueueServiceTest {

	@Autowired
	private S3ObjectDeleteQueueService queueService;

	@Autowired
	private S3PendingObjectDeleteRepository pendingRepository;

	@Autowired
	private PlatformTransactionManager transactionManager;

	@MockitoBean
	private S3Client s3Client;

	@Test
	void deletesFromS3AfterCommitAndRemovesQueueRow() {
		when(s3Client.deleteObject(any(DeleteObjectRequest.class))).thenReturn(DeleteObjectResponse.builder().build());
		String key = "community-posts/wd-test/" + System.nanoTime();
		TransactionTemplate tx = new TransactionTemplate(transactionManager);
		tx.executeWithoutResult(status -> queueService.enqueueForDeleteAfterCommit(key));
		assertThat(pendingRepository.findByObjectKey(key)).isEmpty();
		verify(s3Client, times(1)).deleteObject(any(DeleteObjectRequest.class));
	}

	@Test
	void rollbackRemovesPendingRowAndSkipsS3Delete() {
		String key = "community-posts/wd-rollback/" + System.nanoTime();
		TransactionTemplate tx = new TransactionTemplate(transactionManager);
		tx.executeWithoutResult(status -> {
			queueService.enqueueForDeleteAfterCommit(key);
			status.setRollbackOnly();
		});
		assertThat(pendingRepository.findByObjectKey(key)).isEmpty();
		verify(s3Client, never()).deleteObject(any(DeleteObjectRequest.class));
	}

	@Test
	void duplicateEnqueueCreatesSingleRow() {
		when(s3Client.deleteObject(any(DeleteObjectRequest.class))).thenReturn(DeleteObjectResponse.builder().build());
		String key = "community-posts/wd-dup/" + System.nanoTime();
		TransactionTemplate tx = new TransactionTemplate(transactionManager);
		tx.executeWithoutResult(status -> {
			queueService.enqueueForDeleteAfterCommit(key);
			assertThat(pendingRepository.findAll()).filteredOn(row -> key.equals(row.getObjectKey())).hasSize(1);
			queueService.enqueueForDeleteAfterCommit(key);
			assertThat(pendingRepository.findAll()).filteredOn(row -> key.equals(row.getObjectKey())).hasSize(1);
		});
		verify(s3Client, times(1)).deleteObject(any(DeleteObjectRequest.class));
	}

	@Test
	void s3FailureKeepsQueueAndIncrementsAttempts() {
		S3Exception failure = (S3Exception) S3Exception.builder()
				.message("access denied")
				.awsErrorDetails(AwsErrorDetails.builder().errorCode("AccessDenied").build())
				.build();
		when(s3Client.deleteObject(any(DeleteObjectRequest.class))).thenThrow(failure);
		String key = "community-posts/wd-fail/" + System.nanoTime();
		TransactionTemplate tx = new TransactionTemplate(transactionManager);
		tx.executeWithoutResult(status -> queueService.enqueueForDeleteAfterCommit(key));
		var row = pendingRepository.findByObjectKey(key).orElseThrow();
		assertThat(row.getAttemptCount()).isGreaterThanOrEqualTo(1);
	}

	@Test
	void retryPendingDeletionsRemovesRowOnSuccess() {
		String key = "community-posts/wd-retry/" + System.nanoTime();
		pendingRepository.save(new com.kimbo.emotion_community_api.entity.S3PendingObjectDelete(key));
		when(s3Client.deleteObject(any(DeleteObjectRequest.class))).thenReturn(DeleteObjectResponse.builder().build());
		int removed = queueService.retryPendingDeletions();
		assertThat(removed).isGreaterThanOrEqualTo(1);
		assertThat(pendingRepository.findByObjectKey(key)).isEmpty();
	}
}