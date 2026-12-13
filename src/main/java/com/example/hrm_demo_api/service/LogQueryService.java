package com.example.hrm_demo_api.service;

import java.util.List;
import java.util.function.ToLongFunction;

import com.example.hrm_demo_api.dto.log.ApplicationLogResponse;
import com.example.hrm_demo_api.dto.log.AuditLogResponse;
import com.example.hrm_demo_api.dto.log.LogPage;
import com.example.hrm_demo_api.repository.LogQueryRepository;
import org.springframework.stereotype.Service;

@Service
public class LogQueryService {

    private final LogQueryRepository repository;

    public LogQueryService(LogQueryRepository repository) {
        this.repository = repository;
    }

    public LogPage<ApplicationLogResponse> getApplicationLogs(
            String level, Long beforeId, int size
    ) {
        return toPage(
                repository.findApplicationLogs(level, beforeId, size + 1),
                size,
                ApplicationLogResponse::id
        );
    }

    public LogPage<AuditLogResponse> getAuditLogs(
            String entityType, Long entityId, Long beforeId, int size
    ) {
        return toPage(
                repository.findAuditLogs(entityType, entityId, beforeId, size + 1),
                size,
                AuditLogResponse::id
        );
    }

    private <T> LogPage<T> toPage(List<T> rows, int size, ToLongFunction<T> idOf) {
        if (rows.size() <= size) {
            return new LogPage<>(rows, null);
        }

        List<T> items = List.copyOf(rows.subList(0, size));
        return new LogPage<>(items, idOf.applyAsLong(items.getLast()));
    }
}