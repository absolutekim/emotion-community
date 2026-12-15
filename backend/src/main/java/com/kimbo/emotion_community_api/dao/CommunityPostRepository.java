package com.kimbo.emotion_community_api.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kimbo.emotion_community_api.entity.CommunityPost;

public interface CommunityPostRepository extends JpaRepository<CommunityPost, Long> {

	List<CommunityPost> findAllByOrderByCreatedAtDescIdDesc();

	@Query("""
			SELECT p
			FROM CommunityPost p
			LEFT JOIN FETCH p.author
			ORDER BY p.createdAt DESC, p.id DESC
			""")
	List<CommunityPost> findAllWithAuthorByOrderByCreatedAtDescIdDesc();

	@Query("""
			SELECT p
			FROM CommunityPost p
			LEFT JOIN FETCH p.author
			ORDER BY p.createdAt DESC, p.id DESC
			""")
	List<CommunityPost> findAllWithAuthorByOrderByCreatedAtDescIdDesc(Pageable pageable);

	@Query("""
			SELECT p
			FROM CommunityPost p
			LEFT JOIN FETCH p.author
			WHERE p.createdAt < :cursorCreatedAt
			OR (p.createdAt = :cursorCreatedAt AND p.id < :cursorId)
			ORDER BY p.createdAt DESC, p.id DESC
			""")
	List<CommunityPost> findPageWithAuthorBeforeCursor(
			@Param("cursorCreatedAt") Instant cursorCreatedAt,
			@Param("cursorId") long cursorId,
			Pageable pageable);

	@Query("""
			SELECT p
			FROM CommunityPost p
			LEFT JOIN FETCH p.author
			WHERE p.createdAt > :cursorCreatedAt
			OR (p.createdAt = :cursorCreatedAt AND p.id > :cursorId)
			ORDER BY p.createdAt DESC, p.id DESC
			""")
	List<CommunityPost> findPageWithAuthorNewerThanCursor(
			@Param("cursorCreatedAt") Instant cursorCreatedAt,
			@Param("cursorId") long cursorId,
			Pageable pageable);

	@Query("""
			SELECT p
			FROM CommunityPost p
			LEFT JOIN FETCH p.author
			WHERE p.createdAt < :anchorCreatedAt
			OR (p.createdAt = :anchorCreatedAt AND p.id <= :anchorId)
			ORDER BY p.createdAt DESC, p.id DESC
			""")
	List<CommunityPost> findPageWithAuthorFromAnchorInclusive(
			@Param("anchorCreatedAt") Instant anchorCreatedAt,
			@Param("anchorId") long anchorId,
			Pageable pageable);

	Optional<CommunityPost> findByIdAndAuthor_Id(long id, long authorId);

	List<CommunityPost> findByAuthor_IdOrderByCreatedAtDescIdDesc(long authorId);

	long countByAuthor_Id(long authorId);

	@Query("""
			SELECT p
			FROM CommunityPost p
			LEFT JOIN FETCH p.author
			WHERE p.id = :id
			""")
	Optional<CommunityPost> findByIdWithAuthor(@Param("id") long id);

	@Query("""
			SELECT COUNT(p)
			FROM CommunityPost p
			WHERE p.createdAt > :anchorCreatedAt
			OR (p.createdAt = :anchorCreatedAt AND p.id > :anchorId)
			""")
	long countNewerThan(
			@Param("anchorCreatedAt") Instant anchorCreatedAt,
			@Param("anchorId") long anchorId);
}