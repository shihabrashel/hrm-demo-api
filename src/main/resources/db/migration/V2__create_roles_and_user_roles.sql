CREATE TABLE roles (
                       id BIGINT NOT NULL AUTO_INCREMENT,
                       code VARCHAR(50) NOT NULL,
                       name VARCHAR(100) NOT NULL,
                       is_active BIT(1) NOT NULL DEFAULT b'1',

                       CONSTRAINT pk_roles PRIMARY KEY (id),
                       CONSTRAINT uq_roles_code UNIQUE (code)
) ENGINE=InnoDB;

CREATE TABLE user_roles (
                            user_id BIGINT NOT NULL,
                            role_id BIGINT NOT NULL,
                            assigned_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

                            CONSTRAINT pk_user_roles PRIMARY KEY (user_id, role_id),
                            CONSTRAINT fk_user_roles_user
                                FOREIGN KEY (user_id) REFERENCES users (id),
                            CONSTRAINT fk_user_roles_role
                                FOREIGN KEY (role_id) REFERENCES roles (id)
) ENGINE=InnoDB;

INSERT INTO roles (code, name)
VALUES
    ('HR_ADMIN', 'HR Admin'),
    ('EMPLOYEE', 'Employee');