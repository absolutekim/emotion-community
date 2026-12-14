package com.kimbo.emotion_community_api.dao;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.kimbo.emotion_community_api.entity.UserProfileAvatarUpload;

public interface UserProfileAvatarUploadRepository extends JpaRepository<UserProfileAvatarUpload, Long> {

	Optional<UserProfileAvatarUpload> findByIdAndUser_IdAndAttachedUserIdIsNull(long id, long userId);
}