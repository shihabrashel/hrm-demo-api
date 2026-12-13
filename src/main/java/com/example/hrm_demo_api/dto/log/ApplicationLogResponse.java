package com.example.hrm_demo_api.dto.log;

import java.time.Instant;

public record ApplicationLogResponse(
        long id,
        Instant loggedAt,
        String level,
        String eventCode,
        String message,
        Long userId
) {
}
