CREATE TABLE refresh_tokens (
                                id BIGINT NOT NULL AUTO_INCREMENT,
                                user_id BIGINT NOT NULL,
                                session_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
                                token_hash BINARY(32) NOT NULL,
                                created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                                expires_at DATETIME(6) NOT NULL,
                                revoked_at DATETIME(6) NULL,

                                CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
                                CONSTRAINT uq_refresh_tokens_token_hash UNIQUE (token_hash),
                                CONSTRAINT fk_refresh_tokens_user
                                    FOREIGN KEY (user_id) REFERENCES users (id),

                                INDEX ix_refresh_tokens_session_id (session_id)
) ENGINE=InnoDB;