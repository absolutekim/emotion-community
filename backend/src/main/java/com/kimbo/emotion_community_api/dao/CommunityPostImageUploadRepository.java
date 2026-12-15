package com.kimbo.emotion_community_api.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kimbo.emotion_community_api.entity.CommunityPostImageUpload;

import jakarta.persistence.LockModeType;

public interface CommunityPostImageUploadRepository extends JpaRepository<CommunityPostImageUpload, Long> {

	Optional<CommunityPostImageUpload> findByIdAndUser_Id(long id, long userId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<CommunityPostImageUpload> findByIdAndUser_IdAndAttachedPostIdIsNull(long id, long userId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT u FROM CommunityPostImageUpload u WHERE u.id = :id AND u.attachedPostId IS NULL")
	Optional<CommunityPostImageUpload> findPendingByIdForUpdate(@Param("id") long id);

	Optional<CommunityPostImageUpload> findByAttachedPostId(long postId);

	Optional<CommunityPostImageUpload> findByObjectKey(String objectKey);

	List<CommunityPostImageUpload> findByAttachedPostIdIsNullAndObjectKeyContaining(String objectKeyFragment);

	List<CommunityPostImageUpload> findByUser_Id(long userId);

	List<CommunityPostImageUpload> findByAttachedPostIdIsNullAndObjectPurgeAfterBeforeAndObjectKeyContaining(
			Instant objectPurgeBefore,
			String objectKeyFragment,
			Pageable pageable);

	void deleteByUser_Id(long userId);
}