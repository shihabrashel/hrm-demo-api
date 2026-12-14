package com.example.hrm_demo_api.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.example.hrm_demo_api.dto.login.LoginRequest;
import com.example.hrm_demo_api.dto.login.LoginResponse;
import com.example.hrm_demo_api.entity.Role;
import com.example.hrm_demo_api.repository.UserRepository;
import com.example.hrm_demo_api.service.JwtService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailPreparationException;
import com.example.hrm_demo_api.dto.login.ChallengeResponse;

@Service
public class OtpService {

    private static final int OTP_TTL_MINUTES = 5;
    private static final int MAX_OTP_ISSUES = 3;
    private static final int MAX_WRONG_CODES = 5;

    private record PendingEmail(String challengeId, String email, String code) {}

    private record Challenge(
            String email,
            byte[] hmac,
            int failedAttempts,
            LocalDateTime expiresAt,
            LocalDateTime consumedAt,
            LocalDateTime invalidatedAt
    ) {}

    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final EmailService emailService;
    private final RefreshTokenService refreshTokenService;
    private final JwtService jwtService;
    private final TransactionTemplate transactions;
    private final SecretKeySpec otpKey;
    private final SecureRandom random = new SecureRandom();
    private final long otpExpiryMinutes;

    public OtpService(
            JdbcTemplate jdbc,
            UserRepository users,
            PasswordEncoder passwords,
            @Qualifier("smtpEmailService")EmailService emailService,
            RefreshTokenService refreshTokenService,
            JwtService jwtService,
            PlatformTransactionManager transactionManager,
            @Value("${app.auth.otp-secret-base64}") String secretBase64,
            @Value("${app.auth.otp-expiry-minutes}") long otpExpiryMinutes
    ) {
        this.jdbc = jdbc;
        this.users = users;
        this.passwords = passwords;
        this.emailService = emailService;
        this.refreshTokenService = refreshTokenService;
        this.jwtService = jwtService;
        this.transactions = new TransactionTemplate(transactionManager);
        this.transactions.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);

        byte[] secret = Base64.getDecoder().decode(secretBase64);
        if (secret.length < 32) {
            throw new IllegalArgumentException("OTP HMAC secret must be at least 32 bytes");
        }
        this.otpKey = new SecretKeySpec(secret, "HmacSHA256");
        this.otpExpiryMinutes=otpExpiryMinutes;
    }

    public ChallengeResponse beginLogin(LoginRequest request) {
        var pending = Objects.requireNonNull(transactions.execute(status -> {
            Long userId = jdbc.query(
                    "SELECT id FROM users WHERE username = ?",
                    (rs, row) -> rs.getLong("id"),
                    request.userName()
            ).stream().findFirst().orElseThrow(this::invalidCredentials);

            var user = users.findByIdForUpdate(userId)
                    .orElseThrow(this::invalidCredentials);

            if (!user.isActive() || user.isDeleted()
                    || !passwords.matches(request.password(), user.getPasswordHash())) {
                throw invalidCredentials();
            }

            String email = user.getEmail();
            if (email == null || email.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "No sign-in email is configured for this account"
                );
            }

            LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
            Long recentIssues = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM login_otp_challenges
                WHERE user_id = ? AND created_at > ?
                """, Long.class, userId, now.minusMinutes(OTP_TTL_MINUTES));

            if (recentIssues != null && recentIssues >= MAX_OTP_ISSUES) {
                throw new ResponseStatusException(
                        HttpStatus.TOO_MANY_REQUESTS, "Too many sign-in codes requested"
                );
            }

            byte[] challengeBytes = new byte[32];
            random.nextBytes(challengeBytes);
            String challengeId = Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(challengeBytes);
            String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));

            jdbc.update("""
                UPDATE login_otp_challenges
                SET invalidated_at = ?
                WHERE user_id = ?
                  AND consumed_at IS NULL
                  AND invalidated_at IS NULL
                  AND expires_at > ?
                """, now, userId, now);

            jdbc.update("""
                INSERT INTO login_otp_challenges
                    (challenge_id, user_id, email_at_issue, otp_hmac, created_at, expires_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, challengeId, userId, email, hmac(challengeId, code),
                    now, now.plusMinutes(OTP_TTL_MINUTES));

            return new PendingEmail(challengeId, email, code);
        }));

        try {
            sendOtpEmail(pending.email(), pending.code(), otpExpiryMinutes);
        } catch (MailException exception) {
            jdbc.update("""
                UPDATE login_otp_challenges SET invalidated_at = ?
                WHERE challenge_id = ? AND consumed_at IS NULL
                """, LocalDateTime.now(ZoneOffset.UTC), pending.challengeId());

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Unable to send the sign-in code"
            );
        }

        return new ChallengeResponse(pending.challengeId(), OTP_TTL_MINUTES * 60);
    }

    public LoginResponse verifyOtp(String challengeId, String code) {
        LoginResponse response = transactions.execute(status -> {
            Long userId = jdbc.query("""
                SELECT user_id FROM login_otp_challenges WHERE challenge_id = ?
                """, (rs, row) -> rs.getLong("user_id"), challengeId)
                    .stream().findFirst().orElse(null);

            if (userId == null) {
                return null;
            }

            var user = users.findByIdForUpdate(userId).orElse(null);
            if (user == null || !user.isActive() || user.isDeleted()) {
                return null;
            }

            Challenge challenge = jdbc.query("""
                SELECT email_at_issue, otp_hmac, failed_attempts,
                       expires_at, consumed_at, invalidated_at
                FROM login_otp_challenges
                WHERE challenge_id = ? AND user_id = ?
                FOR UPDATE
                """, (rs, row) -> new Challenge(
                    rs.getString("email_at_issue"),
                    rs.getBytes("otp_hmac"),
                    rs.getInt("failed_attempts"),
                    rs.getObject("expires_at", LocalDateTime.class),
                    rs.getObject("consumed_at", LocalDateTime.class),
                    rs.getObject("invalidated_at", LocalDateTime.class)
            ), challengeId, userId).stream().findFirst().orElse(null);

            LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
            if (challenge == null || challenge.consumedAt() != null
                    || challenge.invalidatedAt() != null
                    || challenge.failedAttempts() >= MAX_WRONG_CODES
                    || !challenge.expiresAt().isAfter(now)
                    || !Objects.equals(user.getEmail(), challenge.email())) {
                return null;
            }

            if (!MessageDigest.isEqual(challenge.hmac(), hmac(challengeId, code))) {
                int attempts = challenge.failedAttempts() + 1;
                jdbc.update("""
                    UPDATE login_otp_challenges
                    SET failed_attempts = ?, invalidated_at = ?
                    WHERE challenge_id = ?
                    """, attempts, attempts >= MAX_WRONG_CODES ? now : null, challengeId);
                return null;
            }

            String sessionId = UUID.randomUUID().toString();
            var roles = user.getRoles().stream()
                    .filter(Role::isActive)
                    .map(Role::getCode)
                    .sorted()
                    .toList();

            jdbc.update("""
                UPDATE login_otp_challenges SET consumed_at = ? WHERE challenge_id = ?
                """, now, challengeId);

            user.activateVerifiedSession(sessionId, now);

            var refreshToken = refreshTokenService.replaceSession(user, sessionId, now);
            var accessToken = jwtService.generateAccessToken(
                    userId, user.getUsername(), roles, sessionId
            );

            return new LoginResponse(
                    userId, user.getUsername(), roles, accessToken, refreshToken
            );
        });

        if (response == null) {
            throw new BadCredentialsException("Invalid or expired sign-in code");
        }

        return response;
    }

    private byte[] hmac(String challengeId, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(otpKey);
            return mac.doFinal((challengeId + ":" + code).getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to calculate OTP HMAC", exception);
        }
    }

    private BadCredentialsException invalidCredentials() {
        return new BadCredentialsException("Invalid username or password");
    }

    private boolean sendOtpEmail(String recipient, String otp, long expiryMinutes) {
        var template = new ClassPathResource("templates/email/login-otp.html");
        String html;

        try (var input = template.getInputStream()) {
            html = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new MailPreparationException("Could not read login OTP email template", ex);
        }

        var htmlBody = html
                .replace("{{OTP}}", otp)
                .replace("{{EXPIRY_MINUTES}}", Long.toString(expiryMinutes));

        return emailService.send(recipient, "Your HRM sign-in code", htmlBody);
    }
}