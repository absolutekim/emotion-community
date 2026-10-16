ALTER TABLE community_posts
	ADD COLUMN image_object_key VARCHAR(512) NULL;

CREATE TABLE community_post_image_uploads (
	id BIGINT NOT NULL AUTO_INCREMENT,
	user_id BIGINT NOT NULL,
	object_key VARCHAR(512) NOT NULL,
	declared_content_type VARCHAR(64) NOT NULL,
	declared_content_length BIGINT NOT NULL,
	created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
	attached_post_id BIGINT NULL,
	PRIMARY KEY (id),
	CONSTRAINT fk_cp_image_upload_user FOREIGN KEY (user_id) REFERENCES users (id),
	CONSTRAINT uq_cp_image_upload_object_key UNIQUE (object_key),
	KEY idx_cp_image_upload_user_pending (user_id, attached_post_id)
);