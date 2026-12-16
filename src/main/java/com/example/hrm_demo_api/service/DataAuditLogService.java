package com.example.hrm_demo_api.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DataAuditLogService {

    private final JdbcTemplate jdbcTemplate;

    public DataAuditLogService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(
            String entityType,
            long entityId,
            String action,
            String changesJson,
            long changedBy
    ) {
        jdbcTemplate.update("""
                INSERT INTO data_audit_logs (
                    entity_type, entity_id, action, changes, changed_by, change_source
                )
                VALUES (?, ?, ?, ?, ?, 'APPLICATION')
                """, entityType, entityId, action, changesJson, changedBy);
    }
}