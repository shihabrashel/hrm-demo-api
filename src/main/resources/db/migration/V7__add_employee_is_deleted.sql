ALTER TABLE employees
    ADD COLUMN is_deleted BIT(1) NOT NULL DEFAULT b'0';