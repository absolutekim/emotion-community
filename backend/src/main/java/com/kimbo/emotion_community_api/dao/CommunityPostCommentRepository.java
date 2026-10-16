package com.kimbo.emotion_community_api.dao;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kimbo.emotion_community_api.entity.CommunityPostComment;

public interface CommunityPostCommentRepository extends JpaRepository<CommunityPostComment, Long> {

	List<CommunityPostComment> findByPost_IdOrderByCreatedAtAscIdAsc(long postId);

	Optional<CommunityPostComment> findByIdAndAuthor_Id(long id, long authorId);

	boolean existsByIdAndDeletedFalseAndPost_Id(long id, long postId);

	long countByPost_Id(long postId);

	boolean existsByParent_Id(long parentId);

	@Query("""
			SELECT c
			FROM CommunityPostComment c
			JOIN FETCH c.post p
			WHERE c.author.id = :userId AND c.deleted = false
			ORDER BY c.createdAt DESC, c.id DESC
			""")
	List<CommunityPostComment> findVisibleByAuthorOrderByCreatedAtDescIdDesc(@Param("userId") long userId);
}