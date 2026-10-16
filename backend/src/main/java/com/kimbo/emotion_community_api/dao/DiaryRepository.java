package com.kimbo.emotion_community_api.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.kimbo.emotion_community_api.entity.Diary;

public interface DiaryRepository extends JpaRepository<Diary, Long> {

	List<Diary> findByUser_IdOrderByCreatedAtDescIdDesc(Long userId);

	List<Diary> findByUser_IdAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtDescIdDesc(
			Long userId,
			Instant createdAtStartInclusive,
			Instant createdAtEndExclusive);

	Optional<Diary> findByIdAndUser_Id(long id, long userId);
}
