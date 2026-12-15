package com.kimbo.emotion_community_api.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kimbo.emotion_community_api.entity.Diary;

public interface DiaryRepository extends JpaRepository<Diary, Long> {

	@Modifying
	void deleteByUser_Id(long userId);

	List<Diary> findByUser_IdOrderByCreatedAtDescIdDesc(Long userId);

	List<Diary> findByUser_IdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

	@Query("""
			SELECT d
			FROM Diary d
			WHERE d.user.id = :userId
			AND (
				d.createdAt < :cursorCreatedAt
				OR (d.createdAt = :cursorCreatedAt AND d.id < :cursorId))
			ORDER BY d.createdAt DESC, d.id DESC
			""")
	List<Diary> findDiaryPageAfterCursor(
			@Param("userId") long userId,
			@Param("cursorCreatedAt") Instant cursorCreatedAt,
			@Param("cursorId") long cursorId,
			Pageable pageable);

	List<Diary> findByUser_IdAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtDescIdDesc(
			Long userId,
			Instant createdAtStartInclusive,
			Instant createdAtEndExclusive);

	Optional<Diary> findByIdAndUser_Id(long id, long userId);

	@Query("""
			SELECT d
			FROM Diary d
			JOIN FETCH d.user u
			WHERE u.id IN :userIds
			AND d.createdAt >= :startInclusive
			AND d.createdAt < :endExclusive
			ORDER BY d.createdAt DESC, d.id DESC
			""")
	List<Diary> findDiariesForUsersInCreatedAtRange(
			@Param("userIds") Iterable<Long> userIds,
			@Param("startInclusive") Instant startInclusive,
			@Param("endExclusive") Instant endExclusive);
}