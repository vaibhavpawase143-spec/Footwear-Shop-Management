package com.footwear.saas.modules.auth.repository;

import com.footwear.saas.modules.auth.entity.EmailVerificationToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long> {

    @Query("SELECT t FROM EmailVerificationToken t JOIN FETCH t.user WHERE t.tokenHash = :tokenHash")
    Optional<EmailVerificationToken> findByTokenHash(@Param("tokenHash") String tokenHash);

    @Transactional
    @Modifying
    @Query("UPDATE EmailVerificationToken t SET t.isUsed = true, t.usedAt = :now WHERE t.tokenHash = :tokenHash AND t.isUsed = false AND t.expiresAt > :now")
    int consumeTokenAtomically(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

    @Transactional
    @Modifying
    @Query("UPDATE EmailVerificationToken t SET t.isUsed = true, t.usedAt = :now WHERE t.user.id = :userId AND t.isUsed = false")
    void invalidateActiveTokensForUser(@Param("userId") Long userId, @Param("now") Instant now);

    @Transactional
    @Modifying
    @Query("DELETE FROM EmailVerificationToken t WHERE t.expiresAt < :cutoff")
    void deleteExpiredTokens(@Param("cutoff") Instant cutoff);
}

