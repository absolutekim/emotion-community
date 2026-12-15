package com.kimbo.emotion_community_api.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.config.PendingUploadMaintenanceProperties;
import com.kimbo.emotion_community_api.dao.CommunityPostImageUploadRepository;
import com.kimbo.emotion_community_api.dao.UserProfileAvatarUploadRepository;
import com.kimbo.emotion_community_api.dao.UserProfileBackgroundUploadRepository;
import com.kimbo.emotion_community_api.entity.CommunityPostImageUpload;
import com.kimbo.emotion_community_api.entity.UserProfileAvatarUpload;
import com.kimbo.emotion_community_api.entity.UserProfileBackgroundUpload;
import com.kimbo.emotion_community_api.service.S3ObjectDeleteQueueService.ScheduledObjectPurge;

@Service
public class ExpiredPendingUploadCleanupService {

	private static final Logger log = LoggerFactory.getLogger(ExpiredPendingUploadCleanupService.class);
	static final String PENDING_KEY_MARKER = "/pending/";

	private final CommunityPostImageUploadRepository postImageUploadRepository;
	private final UserProfileAvatarUploadRepository avatarUploadRepository;
	private final UserProfileBackgroundUploadRepository backgroundUploadRepository;
	private final S3ObjectDeleteQueueService s3ObjectDeleteQueueService;
	private final PendingUploadMaintenanceProperties properties;
	private final Clock clock;

	public ExpiredPendingUploadCleanupService(
			CommunityPostImageUploadRepository postImageUploadRepository,
			UserProfileAvatarUploadRepository avatarUploadRepository,
			UserProfileBackgroundUploadRepository backgroundUploadRepository,
			S3ObjectDeleteQueueService s3ObjectDeleteQueueService,
			PendingUploadMaintenanceProperties properties,
			Clock clock) {
		this.postImageUploadRepository = postImageUploadRepository;
		this.avatarUploadRepository = avatarUploadRepository;
		this.backgroundUploadRepository = backgroundUploadRepository;
		this.s3ObjectDeleteQueueService = s3ObjectDeleteQueueService;
		this.properties = properties;
		this.clock = clock;
	}

	@Transactional
	public int cleanupExpiredPendingUploads() {
		Instant now = clock.instant();
		int limit = properties.cleanupBatchSize();
		List<ScheduledObjectPurge> purges = new ArrayList<>();
		int removed = 0;

		for (CommunityPostImageUpload candidate : postImageUploadRepository
				.findByAttachedPostIdIsNullAndObjectPurgeAfterBeforeAndObjectKeyContaining(
						now,
						PENDING_KEY_MARKER,
						PageRequest.of(0, limit))) {
			removed += tryQueuePostUploadPurge(candidate.getId(), now, purges);
		}
		for (UserProfileAvatarUpload candidate : avatarUploadRepository
				.findByAttachedUserIdIsNullAndObjectPurgeAfterBeforeAndObjectKeyContaining(
						now,
						PENDING_KEY_MARKER,
						PageRequest.of(0, limit))) {
			removed += tryQueueAvatarUploadPurge(candidate.getId(), now, purges);
		}
		for (UserProfileBackgroundUpload candidate : backgroundUploadRepository
				.findByAttachedUserIdIsNullAndObjectPurgeAfterBeforeAndObjectKeyContaining(
						now,
						PENDING_KEY_MARKER,
						PageRequest.of(0, limit))) {
			removed += tryQueueBackgroundUploadPurge(candidate.getId(), now, purges);
		}

		if (purges.isEmpty()) {
			return 0;
		}

		s3ObjectDeleteQueueService.enqueueScheduledPurgesAfterCommit(purges);
		log.debug("Queued {} expired pending uploads for purge", removed);
		return removed;
	}

	private int tryQueuePostUploadPurge(long uploadId, Instant now, List<ScheduledObjectPurge> purges) {
		return postImageUploadRepository.findPendingByIdForUpdate(uploadId).map(upload -> {
			if (!canPurgePendingUpload(upload.getObjectKey(), upload.isPending(), upload.getObjectPurgeAfter(), now)) {
				return 0;
			}
			purges.add(new ScheduledObjectPurge(upload.getObjectKey(), upload.getObjectPurgeAfter()));
			postImageUploadRepository.delete(upload);
			return 1;
		}).orElse(0);
	}

	private int tryQueueAvatarUploadPurge(long uploadId, Instant now, List<ScheduledObjectPurge> purges) {
		return avatarUploadRepository.findPendingByIdForUpdate(uploadId).map(upload -> {
			if (!canPurgePendingUpload(upload.getObjectKey(), upload.isPending(), upload.getObjectPurgeAfter(), now)) {
				return 0;
			}
			purges.add(new ScheduledObjectPurge(upload.getObjectKey(), upload.getObjectPurgeAfter()));
			avatarUploadRepository.delete(upload);
			return 1;
		}).orElse(0);
	}

	private int tryQueueBackgroundUploadPurge(long uploadId, Instant now, List<ScheduledObjectPurge> purges) {
		return backgroundUploadRepository.findPendingByIdForUpdate(uploadId).map(upload -> {
			if (!canPurgePendingUpload(upload.getObjectKey(), upload.isPending(), upload.getObjectPurgeAfter(), now)) {
				return 0;
			}
			purges.add(new ScheduledObjectPurge(upload.getObjectKey(), upload.getObjectPurgeAfter()));
			backgroundUploadRepository.delete(upload);
			return 1;
		}).orElse(0);
	}

	static boolean isEligiblePendingUpload(String objectKey, boolean pending) {
		return pending
				&& objectKey != null
				&& objectKey.contains(PENDING_KEY_MARKER);
	}

	static boolean canPurgePendingUpload(String objectKey, boolean pending, Instant objectPurgeAfter, Instant now) {
		return isEligiblePendingUpload(objectKey, pending)
				&& objectPurgeAfter != null
				&& !objectPurgeAfter.isAfter(now);
	}
}