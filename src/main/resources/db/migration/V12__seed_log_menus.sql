INSERT INTO menus (code, name, navigate_url, icon, sort_order)
VALUES ('LOGS', 'Logs', NULL, 'file-text', 30);

INSERT INTO menus (parent_id, code, name, navigate_url, icon, sort_order)
SELECT id, 'APPLICATION_LOG', 'Application Log', '/logs/application', 'list', 10
FROM menus
WHERE code = 'LOGS';

INSERT INTO menus (parent_id, code, name, navigate_url, icon, sort_order)
SELECT id, 'AUDIT_LOG', 'Audit Log', NULL, 'history', 20
FROM menus
WHERE code = 'LOGS';

INSERT INTO menus (parent_id, code, name, navigate_url, icon, sort_order)
SELECT id, 'EMPLOYEE_AUDIT_LOG', 'Employee', '/logs/audit/employees', 'users', 10
FROM menus
WHERE code = 'AUDIT_LOG';

INSERT INTO menus (parent_id, code, name, navigate_url, icon, sort_order)
SELECT id, 'USER_AUDIT_LOG', 'User', '/logs/audit/users', 'user', 20
FROM menus
WHERE code = 'AUDIT_LOG';