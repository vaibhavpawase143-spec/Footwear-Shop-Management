package com.footwear.saas.modules.tenant.repository;

import com.footwear.saas.modules.tenant.entity.StaffInvitation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StaffInvitationRepository extends JpaRepository<StaffInvitation, Long> {

    Optional<StaffInvitation> findByIdAndTenantId(Long id, String tenantId);

    Optional<StaffInvitation> findByInvitationTokenHash(String tokenHash);

    List<StaffInvitation> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    Optional<StaffInvitation> findByTenantIdAndEmailAndStatus(String tenantId, String email, String status);

    boolean existsByTenantIdAndEmailAndStatus(String tenantId, String email, String status);
}

