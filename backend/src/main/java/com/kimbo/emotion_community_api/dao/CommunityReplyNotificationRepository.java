package com.kimbo.emotion_community_api.dao;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kimbo.emotion_community_api.entity.CommunityReplyNotification;

public interface CommunityReplyNotificationRepository extends JpaRepository<CommunityReplyNotification, Long> {

	@Query("""
			SELECT n
			FROM CommunityReplyNotification n
			LEFT JOIN FETCH n.replyComment
			WHERE n.recipient.id = :recipientId
			ORDER BY n.createdAt DESC, n.id DESC
			""")
	List<CommunityReplyNotification> findByRecipient_IdOrderByCreatedAtDescIdDesc(@Param("recipientId") long recipientId);

	Optional<CommunityReplyNotification> findByIdAndRecipient_Id(long id, long recipientId);
}