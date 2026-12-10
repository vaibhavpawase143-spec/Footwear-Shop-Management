package com.footwear.saas.modules.auth.repository;

import com.footwear.saas.modules.auth.entity.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    @Query("SELECT p FROM PasswordResetToken p JOIN FETCH p.user WHERE p.tokenHash = :tokenHash")
    Optional<PasswordResetToken> findByTokenHash(@Param("tokenHash") String tokenHash);

    @Transactional
    @Modifying
    @Query("UPDATE PasswordResetToken p SET p.isUsed = true, p.usedAt = :now WHERE p.tokenHash = :tokenHash AND p.isUsed = false AND p.expiresAt > :now")
    int consumeTokenAtomically(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

    @Transactional
    @Modifying
    @Query("UPDATE PasswordResetToken p SET p.isUsed = true, p.usedAt = :now WHERE p.user.id = :userId AND p.isUsed = false")
    void invalidateActiveTokensForUser(@Param("userId") Long userId, @Param("now") Instant now);

    @Transactional
    @Modifying
    @Query("DELETE FROM PasswordResetToken p WHERE p.expiresAt < :cutoff")
    void deleteExpiredTokens(@Param("cutoff") Instant cutoff);
}

