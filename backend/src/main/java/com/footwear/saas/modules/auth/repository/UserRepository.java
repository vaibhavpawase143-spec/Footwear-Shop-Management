package com.footwear.saas.modules.auth.repository;

import com.footwear.saas.modules.auth.entity.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    @EntityGraph(attributePaths = {"roles"})
    Optional<User> findByTenantIdAndUsername(String tenantId, String username);

    @EntityGraph(attributePaths = {"roles"})
    Optional<User> findByTenantIdAndEmail(String tenantId, String email);

    @EntityGraph(attributePaths = {"roles"})
    Optional<User> findByUsername(String username);

    @EntityGraph(attributePaths = {"roles"})
    Optional<User> findByEmail(String email);

    @EntityGraph(attributePaths = {"roles"})
    List<User> findAllByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"roles"})
    List<User> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    @EntityGraph(attributePaths = {"roles"})
    @Override
    Optional<User> findById(Long id);

    @EntityGraph(attributePaths = {"roles"})
    Optional<User> findByIdAndTenantId(Long id, String tenantId);

    boolean existsByIdAndTenantId(Long id, String tenantId);

    long countByTenantId(String tenantId);

    boolean existsByTenantIdAndUsername(String tenantId, String username);

    boolean existsByTenantIdAndEmail(String tenantId, String email);

    @Query("SELECT u.isActive FROM User u WHERE u.id = :id")
    Optional<Boolean> findIsActiveById(@Param("id") Long id);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query(value = """
        UPDATE users 
        SET failed_login_attempts = COALESCE(failed_login_attempts, 0) + 1,
            account_locked_until = CASE 
                WHEN COALESCE(failed_login_attempts, 0) + 1 >= :threshold 
                THEN :lockUntil 
                ELSE account_locked_until 
            END,
            updated_at = CURRENT_TIMESTAMP
        WHERE id = :userId
        """, nativeQuery = true)
    int recordFailedLoginAttempt(
            @Param("userId") Long userId,
            @Param("threshold") int threshold,
            @Param("lockUntil") Instant lockUntil
    );

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query(value = """
        UPDATE users 
        SET failed_login_attempts = COALESCE(failed_login_attempts, 0) + 1,
            updated_at = CURRENT_TIMESTAMP
        WHERE id = :userId
        """, nativeQuery = true)
    int incrementFailedAttemptsOnly(@Param("userId") Long userId);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query(value = """
        UPDATE users 
        SET failed_login_attempts = 0,
            account_locked_until = NULL,
            updated_at = CURRENT_TIMESTAMP
        WHERE id = :userId
        """, nativeQuery = true)
    int resetFailedLoginAttempts(@Param("userId") Long userId);

    @Query(value = "SELECT failed_login_attempts FROM users WHERE id = :userId", nativeQuery = true)
    Integer getFailedLoginAttempts(@Param("userId") Long userId);

    @Query(value = "SELECT account_locked_until FROM users WHERE id = :userId", nativeQuery = true)
    Instant getAccountLockedUntil(@Param("userId") Long userId);
}
