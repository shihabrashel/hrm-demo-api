package com.example.hrm_demo_api.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

@Configuration
public class JwtConfig {
    public static final String ISSUER="hrm-demo-api";

    @Bean
    public SecretKey jwtSigningKey(@Value("${JWT_SECRET_BASE64}") String secretBase64) {
        byte[] keyBytes= Base64.getDecoder().decode(secretBase64);
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("JWT signing key must be at least 32 bytes");
        }
        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }
    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
        return NimbusJwtEncoder.withSecretKey(jwtSigningKey)
                .algorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSigningKey
    ,JdbcTemplate jdbc) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        decoder.setJwtValidator( new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(ISSUER),
                activeSessionValidator(jdbc)
        ));
        return decoder;
    }

    private OAuth2TokenValidator<Jwt> activeSessionValidator(JdbcTemplate jdbc) {
        return jwt -> {
            var invalidSession = OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "Invalid or inactive session", null)
            );

            String subject = jwt.getSubject();
            String sessionId = jwt.getClaimAsString("sid");

            if (subject == null || !subject.matches("[0-9]{1,19}")
                    || sessionId == null || sessionId.isBlank()) {
                return invalidSession;
            }

            var matches = jdbc.queryForList("""
                SELECT active_session_id
                FROM users
                WHERE id = ? AND active_session_id = ?
                """, String.class, subject, sessionId);

            return matches.isEmpty()
                    ? invalidSession
                    : OAuth2TokenValidatorResult.success();
        };
    }
}
