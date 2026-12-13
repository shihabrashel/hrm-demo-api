package com.example.hrm_demo_api.dto.log;

import tools.jackson.databind.JsonNode;

import java.time.Instant;

public record AuditLogResponse(
        long id,
        String entityType,
        long entityId,
        String action,
        JsonNode changes,
        Long changedBy,
        String changedByUsername,
        String changeSource,
        Instant changedAt
) {
}
