package com.footwear.saas.modules.backup.repository;

import com.footwear.saas.modules.backup.entity.BackupSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface BackupSubscriptionRepository extends JpaRepository<BackupSubscription, Long> {

    Optional<BackupSubscription> findByTenantId(String tenantId);

    List<BackupSubscription> findByEntitlementStatusInAndExpiresAtBefore(List<String> statuses, Instant now);
}
