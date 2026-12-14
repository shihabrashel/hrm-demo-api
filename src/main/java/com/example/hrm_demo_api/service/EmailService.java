package com.example.hrm_demo_api.service;

public interface EmailService {
    boolean send(String recipient, String subject, String htpBody);
}
