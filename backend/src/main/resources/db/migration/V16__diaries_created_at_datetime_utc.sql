-- Store diary instants without MySQL TIMESTAMP session-timezone shifting (Instant range queries).
ALTER TABLE diaries
    MODIFY created_at DATETIME(6) NOT NULL;