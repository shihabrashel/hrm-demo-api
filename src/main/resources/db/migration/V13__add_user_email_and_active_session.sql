ALTER TABLE users
    ADD COLUMN email VARCHAR(254) NULL,
    ADD COLUMN email_verified_at DATETIME(6) NULL,
    ADD COLUMN active_session_id CHAR(36)
        CHARACTER SET ascii COLLATE ascii_bin NULL;