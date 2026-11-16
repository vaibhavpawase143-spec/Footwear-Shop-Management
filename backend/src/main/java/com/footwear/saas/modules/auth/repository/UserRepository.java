package com.footwear.saas.modules.auth.repository;

import com.footwear.saas.modules.auth.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByTenantIdAndUsername(String tenantId, String username);

    Optional<User> findByTenantIdAndEmail(String tenantId, String email);

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    List<User> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    long countByTenantId(String tenantId);

    boolean existsByTenantIdAndUsername(String tenantId, String username);

    boolean existsByTenantIdAndEmail(String tenantId, String email);
}
