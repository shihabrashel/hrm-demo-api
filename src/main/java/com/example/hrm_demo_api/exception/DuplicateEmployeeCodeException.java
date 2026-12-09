package com.example.hrm_demo_api.exception;

public class DuplicateEmployeeCodeException extends RuntimeException {
    public DuplicateEmployeeCodeException() {
        super("Employee code already exists.");
    }
}
