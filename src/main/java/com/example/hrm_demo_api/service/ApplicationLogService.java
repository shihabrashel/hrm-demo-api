package com.example.hrm_demo_api.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.Executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class ApplicationLogService {

    public enum Severity {
        INFO,
        WARN,
        ERROR,
        CRITICAL
    }
    private static final Logger API_LOGGER =
            LoggerFactory.getLogger("hrm.api.requests");
    private static final Logger LOGGER =
            LoggerFactory.getLogger(ApplicationLogService.class);

    private final JdbcTemplate jdbcTemplate;
    private final Executor executor;

    public ApplicationLogService(
            JdbcTemplate jdbcTemplate,
            @Qualifier("applicationLogExecutor") Executor executor
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.executor = executor;
    }

    public void log(Severity severity, String eventCode, String message, Long userId) {
        LocalDateTime loggedAt = LocalDateTime.now(ZoneOffset.UTC);

        Level fileLevel = switch (severity) {
            case INFO -> Level.INFO;
            case WARN -> Level.WARN;
            case ERROR, CRITICAL -> Level.ERROR;
        };

        var targetLogger = eventCode.startsWith("HTTP_REQUEST_")
                ? API_LOGGER
                : LOGGER;

        targetLogger.atLevel(fileLevel).log(
                "severity={} event={} userId={} message={}",
                severity, eventCode, userId, message
        );

        executor.execute(() -> {
            try {
                jdbcTemplate.update("""
                    INSERT INTO application_logs
                        (logged_at, level, event_code, message, user_id)
                    VALUES (?, ?, ?, ?, ?)
                    """, loggedAt, severity.name(), eventCode, message, userId);
            } catch (DataAccessException exception) {
                LOGGER.warn(
                        "Application log database write failed. event={} errorType={}",
                        eventCode, exception.getClass().getSimpleName()
                );
            }
        });
    }
}