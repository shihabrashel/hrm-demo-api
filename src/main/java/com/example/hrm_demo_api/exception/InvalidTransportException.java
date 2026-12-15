package com.example.hrm_demo_api.exception;

public class InvalidTransportException extends RuntimeException {
    public InvalidTransportException() {
        super("Invalid encrypted request");
    }
}
