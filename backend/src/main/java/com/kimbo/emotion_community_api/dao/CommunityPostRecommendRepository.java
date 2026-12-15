package com.kimbo.emotion_community_api.dao;

import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kimbo.emotion_community_api.entity.CommunityPostRecommend;

public interface CommunityPostRecommendRepository extends JpaRepository<CommunityPostRecommend, Long> {

	void deleteByPost_IdAndUser_Id(long postId, long userId);

	@Modifying
	void deleteByUser_Id(long userId);

	boolean existsByPost_IdAndUser_Id(long postId, long userId);

	@Modifying
	@Query(
			value = "INSERT IGNORE INTO community_post_recommends (post_id, user_id) VALUES (:postId, :userId)",
			nativeQuery = true)
	int insertIgnore(@Param("postId") long postId, @Param("userId") long userId);

	@Query("""
			SELECT r.post.id, COUNT(r)
			FROM CommunityPostRecommend r
			WHERE r.post.id IN :postIds
			GROUP BY r.post.id
			""")
	List<Object[]> countGroupedByPostId(@Param("postIds") Collection<Long> postIds);

	@Query("""
			SELECT r.post.id
			FROM CommunityPostRecommend r
			WHERE r.user.id = :userId AND r.post.id IN :postIds
			""")
	Set<Long> findPostIdsRecommendedByUser(@Param("userId") long userId, @Param("postIds") Collection<Long> postIds);
}