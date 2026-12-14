package com.example.hrm_demo_api.repository;

import com.example.hrm_demo_api.entity.RefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;


@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findByTokenHash(byte[] tokenHash);

    @Modifying
    @Query("""
    update RefreshToken token
    set token.revokedAt = :now
    where token.sessionId = :sessionId
      and token.revokedAt is null
    """)
    void revokeSession(
            @Param("sessionId") String sessionId,
            @Param("now") LocalDateTime now
    );

    @Modifying
    @Query("""
    update RefreshToken t
    set t.revokedAt = :now
    where t.user.id = :userId and t.revokedAt is null
    """)
    void revokeAllForUser(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    @Query("""
    select t.user.id
    from RefreshToken t
    where t.tokenHash = :tokenHash
    """)
    Optional<Long> findUserIdByTokenHash(@Param("tokenHash") byte[] tokenHash);
}
