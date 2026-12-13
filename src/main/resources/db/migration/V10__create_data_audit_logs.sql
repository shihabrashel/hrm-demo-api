CREATE TABLE data_audit_logs (
                                 id BIGINT NOT NULL AUTO_INCREMENT,
                                 entity_type VARCHAR(30) NOT NULL,
                                 entity_id BIGINT NOT NULL,
                                 action VARCHAR(20) NOT NULL,
                                 changes JSON NOT NULL,
                                 changed_by BIGINT NULL,
                                 change_source VARCHAR(20) NOT NULL,
                                 changed_at DATETIME(6) NOT NULL DEFAULT (UTC_TIMESTAMP(6)),

                                 PRIMARY KEY (id),
                                 INDEX ix_data_audit_entity_history (entity_type, entity_id, id),
                                 CONSTRAINT ck_data_audit_action
                                     CHECK (action IN ('CREATED', 'UPDATED', 'DELETED', 'RESTORED')),
    CONSTRAINT ck_data_audit_source
        CHECK (change_source IN ('APPLICATION', 'DATABASE'))
) ENGINE=InnoDB;