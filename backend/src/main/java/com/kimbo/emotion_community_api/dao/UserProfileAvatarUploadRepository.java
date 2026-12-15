package com.kimbo.emotion_community_api.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kimbo.emotion_community_api.entity.UserProfileAvatarUpload;

import jakarta.persistence.LockModeType;

public interface UserProfileAvatarUploadRepository extends JpaRepository<UserProfileAvatarUpload, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<UserProfileAvatarUpload> findByIdAndUser_IdAndAttachedUserIdIsNull(long id, long userId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT u FROM UserProfileAvatarUpload u WHERE u.id = :id AND u.attachedUserId IS NULL")
	Optional<UserProfileAvatarUpload> findPendingByIdForUpdate(@Param("id") long id);

	List<UserProfileAvatarUpload> findByUser_Id(long userId);

	List<UserProfileAvatarUpload> findByAttachedUserIdIsNullAndObjectPurgeAfterBeforeAndObjectKeyContaining(
			Instant objectPurgeBefore,
			String objectKeyFragment,
			Pageable pageable);

	void deleteByUser_Id(long userId);
}