CREATE TABLE users (
                       id BIGINT NOT NULL AUTO_INCREMENT,
                       username VARCHAR(100) NOT NULL,
                       password_hash VARCHAR(255) NOT NULL,
                       is_active BOOLEAN NOT NULL DEFAULT TRUE,

                       created_on DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                       created_by BIGINT NULL,
                       updated_on DATETIME(6) NULL,
                       updated_by BIGINT NULL,

                       CONSTRAINT pk_users PRIMARY KEY (id),
                       CONSTRAINT uq_users_username UNIQUE (username),
                       CONSTRAINT fk_users_created_by FOREIGN KEY (created_by) REFERENCES users (id),
                       CONSTRAINT fk_users_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
) ENGINE=InnoDB;