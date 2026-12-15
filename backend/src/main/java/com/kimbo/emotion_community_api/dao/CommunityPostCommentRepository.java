package com.kimbo.emotion_community_api.dao;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kimbo.emotion_community_api.entity.CommunityPostComment;

public interface CommunityPostCommentRepository extends JpaRepository<CommunityPostComment, Long> {

	List<CommunityPostComment> findByPost_IdOrderByCreatedAtAscIdAsc(long postId);

	List<CommunityPostComment> findByParent_Id(long parentId);

	List<CommunityPostComment> findAllByAuthor_IdOrderByIdAsc(long authorId);

	@Query("""
			SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END
			FROM CommunityPostComment c
			WHERE c.post.id = :postId
			AND c.author IS NOT NULL
			AND c.author.id <> :authorId
			AND c.authorWithdrawn = false
			AND c.deleted = false
			""")
	boolean existsActiveCommentByOtherUserOnPost(@Param("postId") long postId, @Param("authorId") long authorId);

	Optional<CommunityPostComment> findByIdAndAuthor_Id(long id, long authorId);

	boolean existsByIdAndDeletedFalseAndPost_Id(long id, long postId);

	long countByPost_Id(long postId);

	boolean existsByParent_Id(long parentId);

	@Query("""
			SELECT c
			FROM CommunityPostComment c
			JOIN FETCH c.post p
			WHERE c.author IS NOT NULL AND c.author.id = :userId AND c.deleted = false AND c.authorWithdrawn = false
			ORDER BY c.createdAt DESC, c.id DESC
			""")
	List<CommunityPostComment> findVisibleByAuthorOrderByCreatedAtDescIdDesc(@Param("userId") long userId);
}