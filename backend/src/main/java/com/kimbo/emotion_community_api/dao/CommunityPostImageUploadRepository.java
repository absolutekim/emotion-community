package com.kimbo.emotion_community_api.dao;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.kimbo.emotion_community_api.entity.CommunityPostImageUpload;

public interface CommunityPostImageUploadRepository extends JpaRepository<CommunityPostImageUpload, Long> {

	Optional<CommunityPostImageUpload> findByIdAndUser_Id(long id, long userId);

	Optional<CommunityPostImageUpload> findByIdAndUser_IdAndAttachedPostIdIsNull(long id, long userId);
}