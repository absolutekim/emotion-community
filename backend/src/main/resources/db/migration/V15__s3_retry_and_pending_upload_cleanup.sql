ALTER TABLE s3_pending_object_deletes
    ADD COLUMN next_attempt_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6);

CREATE INDEX idx_s3_pending_object_deletes_next_attempt
    ON s3_pending_object_deletes (next_attempt_at, created_at);

ALTER TABLE community_post_image_uploads
    ADD COLUMN upload_expires_at TIMESTAMP(6) NULL,
    ADD COLUMN object_purge_after TIMESTAMP(6) NULL;

ALTER TABLE user_profile_avatar_uploads
    ADD COLUMN upload_expires_at TIMESTAMP(6) NULL,
    ADD COLUMN object_purge_after TIMESTAMP(6) NULL;

ALTER TABLE user_profile_background_uploads
    ADD COLUMN upload_expires_at TIMESTAMP(6) NULL,
    ADD COLUMN object_purge_after TIMESTAMP(6) NULL;

UPDATE community_post_image_uploads
SET upload_expires_at = created_at + INTERVAL 10 MINUTE,
    object_purge_after = created_at + INTERVAL 15 MINUTE
WHERE upload_expires_at IS NULL;

UPDATE user_profile_avatar_uploads
SET upload_expires_at = created_at + INTERVAL 10 MINUTE,
    object_purge_after = created_at + INTERVAL 15 MINUTE
WHERE upload_expires_at IS NULL;

UPDATE user_profile_background_uploads
SET upload_expires_at = created_at + INTERVAL 10 MINUTE,
    object_purge_after = created_at + INTERVAL 15 MINUTE
WHERE upload_expires_at IS NULL;

ALTER TABLE community_post_image_uploads
    MODIFY COLUMN upload_expires_at TIMESTAMP(6) NOT NULL,
    MODIFY COLUMN object_purge_after TIMESTAMP(6) NOT NULL;

ALTER TABLE user_profile_avatar_uploads
    MODIFY COLUMN upload_expires_at TIMESTAMP(6) NOT NULL,
    MODIFY COLUMN object_purge_after TIMESTAMP(6) NOT NULL;

ALTER TABLE user_profile_background_uploads
    MODIFY COLUMN upload_expires_at TIMESTAMP(6) NOT NULL,
    MODIFY COLUMN object_purge_after TIMESTAMP(6) NOT NULL;

CREATE INDEX idx_post_image_uploads_pending_purge
    ON community_post_image_uploads (object_purge_after, id);

CREATE INDEX idx_avatar_uploads_pending_purge
    ON user_profile_avatar_uploads (object_purge_after, id);

CREATE INDEX idx_background_uploads_pending_purge
    ON user_profile_background_uploads (object_purge_after, id);