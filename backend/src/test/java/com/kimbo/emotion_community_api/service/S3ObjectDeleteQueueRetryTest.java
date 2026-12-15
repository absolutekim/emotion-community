package com.kimbo.emotion_community_api.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.kimbo.emotion_community_api.dao.S3PendingObjectDeleteRepository;
import com.kimbo.emotion_community_api.entity.S3PendingObjectDelete;

import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

@SpringBootTest(properties = {
		"spring.session.store-type=none",
		"emotion.s3-delete-retry.initial-backoff=30s",
		"emotion.s3-delete-retry.max-backoff=1h",
})
class S3ObjectDeleteQueueRetryTest {

	private static final Instant FIXED_NOW = Instant.parse("2031-06-01T12:00:00Z");

	@TestConfiguration
	static class FixedClockConfig {

		@Bean
		@Primary
		Clock fixedClock() {
			return Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
		}
	}

	@Autowired
	private S3ObjectDeleteQueueService queueService;

	@Autowired
	private S3PendingObjectDeleteRepository pendingRepository;

	@Autowired
	private PlatformTransactionManager transactionManager;

	@MockitoBean
	private S3Client s3Client;

	@Test
	void retrySkipsRowsUntilNextAttemptAt() {
		String key = "community-posts/retry-future/" + System.nanoTime();
		S3PendingObjectDelete row = new S3PendingObjectDelete(key, FIXED_NOW.plus(1, ChronoUnit.HOURS));
		pendingRepository.save(row);

		int removed = queueService.retryPendingDeletions();

		assertThat(removed).isEqualTo(0);
		verify(s3Client, times(0)).deleteObject(any(DeleteObjectRequest.class));
	}

	@Test
	void retryAppliesBackoffAfterFailure() {
		S3Exception failure = (S3Exception) S3Exception.builder()
				.message("slow down")
				.awsErrorDetails(AwsErrorDetails.builder().errorCode("SlowDown").build())
				.build();
		when(s3Client.deleteObject(any(DeleteObjectRequest.class))).thenThrow(failure);

		String key = "community-posts/retry-fail/" + System.nanoTime();
		pendingRepository.save(new S3PendingObjectDelete(key, FIXED_NOW.minus(1, ChronoUnit.SECONDS)));

		queueService.retryPendingDeletions();

		S3PendingObjectDelete row = pendingRepository.findByObjectKey(key).orElseThrow();
		assertThat(row.getAttemptCount()).isEqualTo(1);
		assertThat(row.getNextAttemptAt()).isAfter(FIXED_NOW);
	}

	@Test
	void scheduledPurgeDefersImmediateDeleteUntilDue() {
		when(s3Client.deleteObject(any(DeleteObjectRequest.class))).thenReturn(DeleteObjectResponse.builder().build());
		String key = "community-posts/pending/1/deferred";
		Instant purgeAfter = FIXED_NOW.plus(10, ChronoUnit.MINUTES);

		TransactionTemplate tx = new TransactionTemplate(transactionManager);
		tx.executeWithoutResult(status -> queueService.enqueueScheduledPurgeAfterCommit(key, purgeAfter));

		assertThat(pendingRepository.findByObjectKey(key)).isPresent();
		verify(s3Client, times(0)).deleteObject(any(DeleteObjectRequest.class));
	}
}