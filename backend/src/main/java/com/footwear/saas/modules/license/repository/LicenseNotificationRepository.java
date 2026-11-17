package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.LicenseNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LicenseNotificationRepository extends JpaRepository<LicenseNotification, Long> {

    List<LicenseNotification> findByTenantIdAndChannelOrderByCreatedAtDesc(String tenantId, String channel);

    List<LicenseNotification> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    List<LicenseNotification> findByStatusAndChannel(String status, String channel);

    boolean existsByTenantIdAndNotificationTypeAndChannel(String tenantId, String notificationType, String channel);
}

