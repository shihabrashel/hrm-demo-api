CREATE TABLE employees (
                           id BIGINT NOT NULL AUTO_INCREMENT,
                           employee_code VARCHAR(50) NOT NULL,
                           full_name VARCHAR(150) NOT NULL,
                           user_id BIGINT NULL,
                           is_active BIT(1) NOT NULL DEFAULT b'1',

                           created_on DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                           created_by BIGINT NULL,
                           updated_on DATETIME(6) NULL,
                           updated_by BIGINT NULL,

                           CONSTRAINT pk_employees PRIMARY KEY (id),
                           CONSTRAINT uq_employees_employee_code UNIQUE (employee_code),
                           CONSTRAINT uq_employees_user_id UNIQUE (user_id),
                           CONSTRAINT fk_employees_user FOREIGN KEY (user_id) REFERENCES users (id),
                           CONSTRAINT fk_employees_created_by FOREIGN KEY (created_by) REFERENCES users (id),
                           CONSTRAINT fk_employees_updated_by FOREIGN KEY (updated_by) REFERENCES users (id)
) ENGINE=InnoDB;