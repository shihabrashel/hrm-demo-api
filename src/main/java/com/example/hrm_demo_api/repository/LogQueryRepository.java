package com.example.hrm_demo_api.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import com.example.hrm_demo_api.dto.log.ApplicationLogResponse;
import com.example.hrm_demo_api.dto.log.AuditLogResponse;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class LogQueryRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper jsonMapper;

    public LogQueryRepository(NamedParameterJdbcTemplate jdbc
            , JsonMapper jsonMapper) {
        this.jdbc = jdbc;
        this.jsonMapper = jsonMapper;
    }

    public List<ApplicationLogResponse> findApplicationLogs(
            String level, Long beforeId, int limit
    ) {
        var params = new MapSqlParameterSource()
                .addValue("level", level, Types.VARCHAR)
                .addValue("beforeId", beforeId, Types.BIGINT)
                .addValue("limit", limit, Types.INTEGER);

        return jdbc.query("""
            SELECT id, logged_at, level, event_code, message, user_id
            FROM application_logs
            WHERE (:level IS NULL OR level = :level)
              AND (:beforeId IS NULL OR id < :beforeId)
            ORDER BY id DESC
            LIMIT :limit
            """, params, (rs, rowNum) -> new ApplicationLogResponse(
                rs.getLong("id"),
                readUtc(rs, "logged_at"),
                rs.getString("level"),
                rs.getString("event_code"),
                rs.getString("message"),
                rs.getObject("user_id", Long.class)
        ));
    }

    public List<AuditLogResponse> findAuditLogs(
            String entityType, Long entityId, Long beforeId, int limit
    ) {
        var params = new MapSqlParameterSource()
                .addValue("entityType", entityType, Types.VARCHAR)
                .addValue("entityId", entityId, Types.BIGINT)
                .addValue("beforeId", beforeId, Types.BIGINT)
                .addValue("limit", limit, Types.INTEGER);

        return jdbc.query("""
            SELECT a.id, a.entity_type, a.entity_id, a.action, a.changes,
                   a.changed_by, u.username AS changed_by_username,
                   a.change_source, a.changed_at
            FROM data_audit_logs a
            LEFT JOIN users u ON u.id = a.changed_by
            WHERE a.entity_type = :entityType
              AND (:entityId IS NULL OR a.entity_id = :entityId)
              AND (:beforeId IS NULL OR a.id < :beforeId)
            ORDER BY a.id DESC
            LIMIT :limit
            """, params, (rs, rowNum) -> new AuditLogResponse(
                rs.getLong("id"),
                rs.getString("entity_type"),
                rs.getLong("entity_id"),
                rs.getString("action"),
                jsonMapper.readTree(rs.getString("changes")),
                rs.getObject("changed_by", Long.class),
                rs.getString("changed_by_username"),
                rs.getString("change_source"),
                readUtc(rs, "changed_at")
        ));
    }

    private Instant readUtc(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}