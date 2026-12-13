DROP TRIGGER IF EXISTS trg_employees_after_update_audit;

DELIMITER $$

CREATE TRIGGER trg_employees_audit_insert
    AFTER INSERT ON employees
    FOR EACH ROW
BEGIN
    INSERT INTO data_audit_logs
    (entity_type, entity_id, action, changes, changed_by, change_source)
    VALUES (
               'EMPLOYEE', NEW.id, 'CREATED',
               JSON_OBJECT('new', JSON_OBJECT(
                       'employeeCode', NEW.employee_code,
                       'fullName', NEW.full_name,
                       'isActive', IF(NEW.is_active = b'1', 1, 0),
                       'userId', NEW.user_id
                                  )),
               @hrm_audit_actor_id,
               IF(@hrm_audit_actor_id IS NULL, 'DATABASE', 'APPLICATION')
           );
    END$$

    CREATE TRIGGER trg_employees_audit_update
        AFTER UPDATE ON employees
        FOR EACH ROW
    BEGIN
        DECLARE audit_changes JSON;
    DECLARE audit_action VARCHAR(20) DEFAULT 'UPDATED';

    SET audit_changes = JSON_OBJECT();

    IF NOT (CAST(OLD.employee_code AS BINARY) <=> CAST(NEW.employee_code AS BINARY)) THEN
        SET audit_changes = JSON_SET(audit_changes, '$.employeeCode',
            JSON_OBJECT('old', OLD.employee_code, 'new', NEW.employee_code));
    END IF;

    IF NOT (CAST(OLD.full_name AS BINARY) <=> CAST(NEW.full_name AS BINARY)) THEN
        SET audit_changes = JSON_SET(audit_changes, '$.fullName',
            JSON_OBJECT('old', OLD.full_name, 'new', NEW.full_name));
END IF;

IF NOT (OLD.is_active <=> NEW.is_active) THEN
        SET audit_changes = JSON_SET(audit_changes, '$.isActive',
            JSON_OBJECT('old', IF(OLD.is_active = b'1', 1, 0),
                        'new', IF(NEW.is_active = b'1', 1, 0)));
END IF;

    IF NOT (OLD.user_id <=> NEW.user_id) THEN
        SET audit_changes = JSON_SET(audit_changes, '$.userId',
            JSON_OBJECT('old', OLD.user_id, 'new', NEW.user_id));
END IF;

    IF NOT (OLD.is_deleted <=> NEW.is_deleted) THEN
        SET audit_action = IF(NEW.is_deleted = b'1', 'DELETED', 'RESTORED');
        SET audit_changes = JSON_SET(audit_changes, '$.isDeleted',
            JSON_OBJECT('old', IF(OLD.is_deleted = b'1', 1, 0),
                        'new', IF(NEW.is_deleted = b'1', 1, 0)));
END IF;

    IF JSON_LENGTH(audit_changes) > 0 THEN
        INSERT INTO data_audit_logs
            (entity_type, entity_id, action, changes, changed_by, change_source)
        VALUES (
            'EMPLOYEE', NEW.id, audit_action, audit_changes,
            @hrm_audit_actor_id,
            IF(@hrm_audit_actor_id IS NULL, 'DATABASE', 'APPLICATION')
        );
END IF;
END$$

CREATE TRIGGER trg_employees_audit_delete
    AFTER DELETE ON employees
    FOR EACH ROW
BEGIN
    INSERT INTO data_audit_logs
    (entity_type, entity_id, action, changes, changed_by, change_source)
    VALUES (
               'EMPLOYEE', OLD.id, 'DELETED',
               JSON_OBJECT(
                       'deleteType', 'HARD',
                       'old', JSON_OBJECT(
                               'employeeCode', OLD.employee_code,
                               'fullName', OLD.full_name,
                               'isActive', IF(OLD.is_active = b'1', 1, 0),
                               'userId', OLD.user_id
                              )
               ),
               @hrm_audit_actor_id,
               IF(@hrm_audit_actor_id IS NULL, 'DATABASE', 'APPLICATION')
           );
    END$$

    CREATE TRIGGER trg_users_audit_insert
        AFTER INSERT ON users
        FOR EACH ROW
    BEGIN
        INSERT INTO data_audit_logs
        (entity_type, entity_id, action, changes, changed_by, change_source)
        VALUES (
                   'USER', NEW.id, 'CREATED',
                   JSON_OBJECT('new', JSON_OBJECT(
                           'username', NEW.username,
                           'isActive', IF(NEW.is_active = b'1', 1, 0)
                                      )),
                   @hrm_audit_actor_id,
                   IF(@hrm_audit_actor_id IS NULL, 'DATABASE', 'APPLICATION')
               );
        END$$

        CREATE TRIGGER trg_users_audit_update
            AFTER UPDATE ON users
            FOR EACH ROW
        BEGIN
            DECLARE audit_changes JSON;
    DECLARE audit_action VARCHAR(20) DEFAULT 'UPDATED';

    SET audit_changes = JSON_OBJECT();

    IF NOT (CAST(OLD.username AS BINARY) <=> CAST(NEW.username AS BINARY)) THEN
        SET audit_changes = JSON_SET(audit_changes, '$.username',
            JSON_OBJECT('old', OLD.username, 'new', NEW.username));
        END IF;

        IF NOT (OLD.is_active <=> NEW.is_active) THEN
        SET audit_changes = JSON_SET(audit_changes, '$.isActive',
            JSON_OBJECT('old', IF(OLD.is_active = b'1', 1, 0),
                        'new', IF(NEW.is_active = b'1', 1, 0)));
    END IF;

    IF NOT (CAST(OLD.password_hash AS BINARY) <=> CAST(NEW.password_hash AS BINARY)) THEN
        SET audit_changes = JSON_SET(audit_changes, '$.passwordChanged', 1);
END IF;

IF NOT (OLD.is_deleted <=> NEW.is_deleted) THEN
        SET audit_action = IF(NEW.is_deleted = b'1', 'DELETED', 'RESTORED');
        SET audit_changes = JSON_SET(audit_changes, '$.isDeleted',
            JSON_OBJECT('old', IF(OLD.is_deleted = b'1', 1, 0),
                        'new', IF(NEW.is_deleted = b'1', 1, 0)));
END IF;

    IF JSON_LENGTH(audit_changes) > 0 THEN
        INSERT INTO data_audit_logs
            (entity_type, entity_id, action, changes, changed_by, change_source)
        VALUES (
            'USER', NEW.id, audit_action, audit_changes,
            @hrm_audit_actor_id,
            IF(@hrm_audit_actor_id IS NULL, 'DATABASE', 'APPLICATION')
        );
END IF;
END$$

CREATE TRIGGER trg_users_audit_delete
    AFTER DELETE ON users
    FOR EACH ROW
BEGIN
    INSERT INTO data_audit_logs
    (entity_type, entity_id, action, changes, changed_by, change_source)
    VALUES (
               'USER', OLD.id, 'DELETED',
               JSON_OBJECT(
                       'deleteType', 'HARD',
                       'old', JSON_OBJECT(
                               'username', OLD.username,
                               'isActive', IF(OLD.is_active = b'1', 1, 0)
                              )
               ),
               @hrm_audit_actor_id,
               IF(@hrm_audit_actor_id IS NULL, 'DATABASE', 'APPLICATION')
           );
    END$$

    DELIMITER ;