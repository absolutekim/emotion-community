package com.kimbo.emotion_community_api.dao;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.kimbo.emotion_community_api.entity.UserProfileBackgroundUpload;

public interface UserProfileBackgroundUploadRepository extends JpaRepository<UserProfileBackgroundUpload, Long> {

	Optional<UserProfileBackgroundUpload> findByIdAndUser_IdAndAttachedUserIdIsNull(long id, long userId);

	List<UserProfileBackgroundUpload> findByUser_Id(long userId);

	void deleteByUser_Id(long userId);
}