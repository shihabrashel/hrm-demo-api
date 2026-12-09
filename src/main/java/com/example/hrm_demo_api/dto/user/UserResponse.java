package com.example.hrm_demo_api.dto.user;

public record UserResponse(
        Long id,
        Long employeeId,
        String username,
        boolean active
) {
}