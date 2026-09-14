package com.kimbo.emotion_community_api.dao;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.kimbo.emotion_community_api.entity.CommunityPost;

public interface CommunityPostRepository extends JpaRepository<CommunityPost, Long> {

	List<CommunityPost> findAllByOrderByCreatedAtDescIdDesc();

	@Query("""
			SELECT p
			FROM CommunityPost p
			JOIN FETCH p.author
			ORDER BY p.createdAt DESC, p.id DESC
			""")
	List<CommunityPost> findAllWithAuthorByOrderByCreatedAtDescIdDesc();

	Optional<CommunityPost> findByIdAndAuthor_Id(long id, long authorId);

	List<CommunityPost> findByAuthor_IdOrderByCreatedAtDescIdDesc(long authorId);
}