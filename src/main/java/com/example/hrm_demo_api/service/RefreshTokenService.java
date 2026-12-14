package com.example.hrm_demo_api.service;

import com.example.hrm_demo_api.dto.login.LoginUser;
import com.example.hrm_demo_api.dto.login.VerifiedRefresh;
import com.example.hrm_demo_api.entity.RefreshToken;
import com.example.hrm_demo_api.entity.Role;
import com.example.hrm_demo_api.entity.User;
import com.example.hrm_demo_api.repository.RefreshTokenRepository;
import com.example.hrm_demo_api.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;

import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.security.MessageDigest;

@Service
public class RefreshTokenService {
    private static final int TOKEN_BYTES = 32;
    public static final Duration SESSION_TTL = Duration.ofDays(7);

    private final SecureRandom secureRandom = new SecureRandom();
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository
    ,UserRepository userRepository){
        this.refreshTokenRepository=refreshTokenRepository;
        this.userRepository=userRepository;
    }

    @Transactional
    public String issueForLogin(Long userId) throws NoSuchAlgorithmException {
        var user=userRepository.getReferenceById(userId);
        var now= LocalDateTime.now(ZoneOffset.UTC);
        var randomBytes=new byte[TOKEN_BYTES];
        secureRandom.nextBytes(randomBytes);
        var rawToken= Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);
        var refreshToken=new RefreshToken(
                user,
                UUID.randomUUID().toString(),
                hashToken(rawToken),
                now,
                now.plus(SESSION_TTL)
        );
        refreshTokenRepository.save(refreshToken);
        return rawToken;
    }


    @Transactional
    public void logout(String rawToken) throws NoSuchAlgorithmException {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }

        refreshTokenRepository.findByTokenHash(hashToken(rawToken))
                .ifPresent(token -> refreshTokenRepository.revokeSession(
                        token.getSessionId(),
                        LocalDateTime.now(ZoneOffset.UTC)
                ));
    }
    @org.springframework.transaction.annotation.Transactional(
            propagation = org.springframework.transaction.annotation.Propagation.MANDATORY
    )
    public String replaceSession(User user, String sessionId, LocalDateTime now) {
        refreshTokenRepository.revokeAllForUser(user.getId(), now);

        String rawToken = generateRawToken();

        try {
            refreshTokenRepository.save(new RefreshToken(
                    user,
                    sessionId,
                    hashToken(rawToken),
                    now,
                    now.plus(SESSION_TTL)
            ));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Unable to issue refresh token", exception);
        }

        return rawToken;
    }

    @Transactional
    public VerifiedRefresh verifyRefreshToken(String rawToken)
            throws NoSuchAlgorithmException {
        if (rawToken == null || rawToken.isBlank()) {
            throw new BadCredentialsException("Invalid refresh token");
        }

        byte[] tokenHash = hashToken(rawToken);

        Long userId = refreshTokenRepository.findUserIdByTokenHash(tokenHash)
                .orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));

        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));

        RefreshToken token = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        String sessionId = token.getSessionId();

        if (!user.isActive()
                || user.isDeleted()
                || token.getRevokedAt() != null
                || !token.getExpiresAt().isAfter(now)
                || !sessionId.equals(user.getActiveSessionId())) {
            throw new BadCredentialsException("Invalid refresh token");
        }

        List<String> roles = user.getRoles().stream()
                .filter(Role::isActive)
                .map(Role::getCode)
                .sorted()
                .toList();

        return new VerifiedRefresh(user.getId(), user.getUsername(), roles, sessionId);
    }

    private byte[] hashToken(String rawToken) throws NoSuchAlgorithmException {
        return MessageDigest.getInstance("SHA-256")
                .digest(rawToken.getBytes(StandardCharsets.UTF_8));
    }
    private String generateRawToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
