CREATE TABLE menus (
                       id BIGINT NOT NULL AUTO_INCREMENT,
                       parent_id BIGINT NULL,
                       code VARCHAR(50) NOT NULL,
                       name VARCHAR(100) NOT NULL,
                       navigate_url VARCHAR(255) NULL,
                       icon VARCHAR(100) NULL,
                       sort_order INT NOT NULL,
                       is_active BIT(1) NOT NULL DEFAULT b'1',

                       CONSTRAINT pk_menus PRIMARY KEY (id),
                       CONSTRAINT uq_menus_code UNIQUE (code),
                       CONSTRAINT fk_menus_parent FOREIGN KEY (parent_id) REFERENCES menus (id),

                       INDEX ix_menus_parent_sort (parent_id, sort_order)
) ENGINE=InnoDB;

INSERT INTO menus (code, name, icon, sort_order)
VALUES
    ('HRM', 'HRM', 'building', 10),
    ('USER', 'User', 'user', 20);

INSERT INTO menus (parent_id, code, name, navigate_url, icon, sort_order)
SELECT id, 'EMPLOYEE', 'Employee', '/hrm/employees', 'users', 10
FROM menus
WHERE code = 'HRM';

INSERT INTO menus (parent_id, code, name, navigate_url, icon, sort_order)
SELECT id, 'ROSTER', 'Roster', '/hrm/rosters', 'calendar-days', 20
FROM menus
WHERE code = 'HRM';