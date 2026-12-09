package com.example.hrm_demo_api.dto.user;

import java.nio.charset.StandardCharsets;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateUserRequest(
        @NotNull Boolean isActive,
        @Size(min = 8, max = 72) String password
) {
    @AssertTrue(message = "Password must not be blank and must be at most 72 bytes in UTF-8.")
    public boolean isPasswordValid() {
        return password == null
                || (!password.isBlank()
                && password.getBytes(StandardCharsets.UTF_8).length <= 72);
    }
}