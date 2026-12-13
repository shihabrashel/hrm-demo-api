package com.example.hrm_demo_api.controller;

import com.example.hrm_demo_api.dto.log.ApplicationLogResponse;
import com.example.hrm_demo_api.dto.log.AuditLogResponse;
import com.example.hrm_demo_api.dto.log.LogPage;
import com.example.hrm_demo_api.service.ApplicationLogService.Severity;
import com.example.hrm_demo_api.service.LogQueryService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("${app.api.base-path}/logs")
@RolesAllowed("HR_ADMIN")
public class LogController {

    public enum AuditEntityType {
        EMPLOYEE, USER
    }

    private final LogQueryService logQueryService;

    public LogController(LogQueryService logQueryService) {
        this.logQueryService = logQueryService;
    }

    @GetMapping("/application")
    public LogPage<ApplicationLogResponse> getApplicationLogs(
            @RequestParam(name = "level", required = false) Severity level,
            @RequestParam(name = "beforeId", required = false) @Positive Long beforeId,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return logQueryService.getApplicationLogs(
                level == null ? null : level.name(), beforeId, size
        );
    }

    @GetMapping("/audit")
    public LogPage<AuditLogResponse> getAuditLogs(
            @RequestParam("entityType") AuditEntityType entityType,
            @RequestParam(name = "entityId", required = false) @Positive Long entityId,
            @RequestParam(name = "beforeId", required = false) @Positive Long beforeId,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return logQueryService.getAuditLogs(entityType.name(), entityId, beforeId, size);
    }
}