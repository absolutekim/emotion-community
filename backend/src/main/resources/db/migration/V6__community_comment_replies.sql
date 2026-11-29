ALTER TABLE community_post_comments
    ADD COLUMN parent_id BIGINT NULL,
    ADD COLUMN deleted TINYINT(1) NOT NULL DEFAULT 0,
    ADD CONSTRAINT fk_community_post_comments_parent
        FOREIGN KEY (parent_id) REFERENCES community_post_comments (id);

CREATE INDEX idx_community_post_comments_parent ON community_post_comments (parent_id);