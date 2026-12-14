package com.example.hrm_demo_api.controller;

import com.example.hrm_demo_api.dto.login.*;
import com.example.hrm_demo_api.exception.LoginRateLimitExceededException;
import com.example.hrm_demo_api.service.*;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.security.NoSuchAlgorithmException;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("${app.api.auth-path}")
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final LoginRateLimiter loginRateLimiter;
    private final OtpService otpService;

    public AuthController(AuthService authService
    , JwtService jwtService
    , RefreshTokenService refreshTokenService
    , LoginRateLimiter loginRateLimiter, OtpService otpService) {
        this.authService=authService;
        this.jwtService=jwtService;
        this.refreshTokenService=refreshTokenService;
        this.loginRateLimiter=loginRateLimiter;
        this.otpService = otpService;
    }

    @PostMapping("/login")
    public ResponseEntity<ChallengeResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest
    ) {
        long retryAfter = loginRateLimiter.retryAfterSeconds(httpRequest.getRemoteAddr());
        if (retryAfter > 0) {
            throw new LoginRateLimitExceededException(retryAfter);
        }

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(otpService.beginLogin(request));
    }
    @PostMapping("/verify-otp")
    public ResponseEntity<LoginResponse> verifyOtp(@Valid @RequestBody VerifyOtpRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(otpService.verifyOtp(request.challengeId(), request.code()));
    }
    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(
            @RequestBody RefreshTokenRequest request
    ) throws NoSuchAlgorithmException {
        var session = refreshTokenService.verifyRefreshToken(request.refreshToken());

        String accessToken = jwtService.generateAccessToken(
                session.userId(),
                session.username(),
                session.roles(),
                session.sessionId()
        );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new LoginResponse(
                        session.userId(),
                        session.username(),
                        session.roles(),
                        accessToken,
                        request.refreshToken()
                ));
    }
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestBody RefreshTokenRequest request)
            throws NoSuchAlgorithmException {
        refreshTokenService.logout(request.refreshToken());
    }
}
