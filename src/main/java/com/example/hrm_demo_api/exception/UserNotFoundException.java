package com.example.hrm_demo_api.exception;

import java.time.LocalDateTime;

public class UserNotFoundException extends RuntimeException {
    public UserNotFoundException(Long id) {
        super("User not found: " + id);
    }
}
