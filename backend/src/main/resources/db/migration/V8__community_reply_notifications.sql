CREATE TABLE community_reply_notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_user_id BIGINT NOT NULL,
    reply_comment_id BIGINT NULL,
    post_id BIGINT NULL,
    actor_display_name VARCHAR(64) NOT NULL,
    post_title VARCHAR(200) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at TIMESTAMP NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_reply_notifications_recipient
        FOREIGN KEY (recipient_user_id) REFERENCES users (id),
    CONSTRAINT fk_reply_notifications_reply
        FOREIGN KEY (reply_comment_id) REFERENCES community_post_comments (id) ON DELETE SET NULL,
    CONSTRAINT fk_reply_notifications_post
        FOREIGN KEY (post_id) REFERENCES community_posts (id) ON DELETE SET NULL,
    INDEX idx_reply_notifications_recipient_created (recipient_user_id, created_at DESC, id DESC)
);