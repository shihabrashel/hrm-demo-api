package com.example.hrm_demo_api.dto.user;

import java.nio.charset.StandardCharsets;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotNull @Positive Long employeeId,
        @NotBlank @Size(max = 100) String username,
        @NotBlank @Size(min = 8, max = 72) String password
) {
    @AssertTrue(message = "Password must be at most 72 bytes in UTF-8.")
    public boolean isPasswordWithinBcryptLimit() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}