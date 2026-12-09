package com.example.hrm_demo_api.dto.employee;

public record EmployeeResponse(
        Long id,
        String employeeCode,
        String fullName,
        boolean active
) {
}