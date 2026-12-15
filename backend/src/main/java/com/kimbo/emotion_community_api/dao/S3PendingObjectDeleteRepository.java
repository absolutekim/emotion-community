package com.kimbo.emotion_community_api.dao;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.kimbo.emotion_community_api.entity.S3PendingObjectDelete;

public interface S3PendingObjectDeleteRepository extends JpaRepository<S3PendingObjectDelete, Long> {

	Optional<S3PendingObjectDelete> findByObjectKey(String objectKey);

	List<S3PendingObjectDelete> findTop50ByOrderByCreatedAtAsc();
}