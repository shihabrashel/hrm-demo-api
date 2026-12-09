package com.example.hrm_demo_api.controller;

import com.example.hrm_demo_api.dto.login.LoginRequest;
import com.example.hrm_demo_api.dto.login.LoginResponse;
import com.example.hrm_demo_api.dto.login.RefreshTokenRequest;
import com.example.hrm_demo_api.exception.LoginRateLimitExceededException;
import com.example.hrm_demo_api.service.AuthService;
import com.example.hrm_demo_api.service.JwtService;
import com.example.hrm_demo_api.service.LoginRateLimiter;
import com.example.hrm_demo_api.service.RefreshTokenService;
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
    private final boolean refreshCookieSecure;
    private final LoginRateLimiter loginRateLimiter;

    public AuthController(AuthService authService
    ,JwtService jwtService
    ,RefreshTokenService refreshTokenService,
    @Value("${REFRESH_COOKIE_SECURE:true}") boolean refreshCookieSecure
    ,LoginRateLimiter loginRateLimiter) {
        this.authService=authService;
        this.jwtService=jwtService;
        this.refreshTokenService=refreshTokenService;
        this.refreshCookieSecure=refreshCookieSecure;
        this.loginRateLimiter=loginRateLimiter;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest request
            ,HttpServletRequest httpRequest) throws NoSuchAlgorithmException {
        long retryAfter = loginRateLimiter.retryAfterSeconds(httpRequest.getRemoteAddr());
        if (retryAfter > 0) {
            throw new LoginRateLimitExceededException(retryAfter);
        }
        var loginUser= authService.verifyCredentials(request);
        var accessToken=jwtService.generateAccessToken(loginUser);
        var refreshToken=refreshTokenService.issueForLogin(loginUser.userId());

        var loginResponse= new LoginResponse(
                loginUser.userId()
                ,loginUser.username()
                ,loginUser.roles()
                ,accessToken
                ,refreshToken);

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(loginResponse);
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(
            @RequestBody RefreshTokenRequest request
            ) throws NoSuchAlgorithmException {
        var user = refreshTokenService.verifyRefreshToken(request.refreshToken());
        var accessToken = jwtService.generateAccessToken(user);

        var response = new LoginResponse(
                user.userId(),
                user.username(),
                user.roles(),
                accessToken,
                request.refreshToken()
        );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestBody RefreshTokenRequest request)
            throws NoSuchAlgorithmException {
        refreshTokenService.logout(request.refreshToken());
    }
}
