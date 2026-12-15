ALTER TABLE community_posts
    MODIFY COLUMN user_id BIGINT NULL,
    ADD COLUMN author_withdrawn TINYINT(1) NOT NULL DEFAULT 0;

ALTER TABLE community_post_comments
    MODIFY COLUMN user_id BIGINT NULL,
    ADD COLUMN author_withdrawn TINYINT(1) NOT NULL DEFAULT 0;

CREATE TABLE s3_pending_object_deletes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    object_key VARCHAR(512) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    attempt_count INT NOT NULL DEFAULT 0,
    last_error VARCHAR(512) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_s3_pending_object_deletes_key UNIQUE (object_key)
);