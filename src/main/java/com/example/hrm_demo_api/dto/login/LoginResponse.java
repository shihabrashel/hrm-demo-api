package com.example.hrm_demo_api.dto.login;

import java.util.List;

public record LoginResponse(Long userId,
                            String username,
                            List<String> roles,
                            String accessToken,
                            String refreshToken) {
}
