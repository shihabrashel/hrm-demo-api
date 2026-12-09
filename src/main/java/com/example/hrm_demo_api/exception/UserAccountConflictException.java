package com.example.hrm_demo_api.exception;

public class UserAccountConflictException extends RuntimeException {
    public UserAccountConflictException(String message) {
        super(message);
    }
}
