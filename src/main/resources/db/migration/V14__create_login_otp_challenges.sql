CREATE TABLE login_otp_challenges (
                                      challenge_id CHAR(43) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
                                      user_id BIGINT NOT NULL,
                                      email_at_issue VARCHAR(254) NOT NULL,
                                      otp_hmac BINARY(32) NOT NULL,
                                      failed_attempts TINYINT UNSIGNED NOT NULL DEFAULT 0,
                                      created_at DATETIME(6) NOT NULL,
                                      expires_at DATETIME(6) NOT NULL,
                                      consumed_at DATETIME(6) NULL,
                                      invalidated_at DATETIME(6) NULL,

                                      PRIMARY KEY (challenge_id),
                                      CONSTRAINT fk_login_otp_user
                                          FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
                                      CONSTRAINT ck_login_otp_expiry
                                          CHECK (expires_at > created_at),
                                      INDEX ix_login_otp_user_created (user_id, created_at),
                                      INDEX ix_login_otp_expiry (expires_at)
) ENGINE=InnoDB;