package com.example.hrm_demo_api.dto.user;

import java.nio.charset.StandardCharsets;

import jakarta.validation.constraints.*;

public record CreateUserRequest(
        @NotNull @Positive Long employeeId,
        @NotBlank @Size(max = 100) String username,
        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email address")
        String email,
        @NotBlank @Size(min = 8, max = 72) String password
) {
    @AssertTrue(message = "Password must be at most 72 bytes in UTF-8.")
    public boolean isPasswordWithinBcryptLimit() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}