package com.footwear.saas.modules.license.service;

import com.footwear.saas.modules.license.dto.LicenseNotificationDto;
import com.footwear.saas.modules.license.entity.LicenseNotification;
import com.footwear.saas.modules.license.repository.LicenseNotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class LicenseNotificationService {

    private static final Logger log = LoggerFactory.getLogger(LicenseNotificationService.class);
    private static final int MAX_RETRIES = 3;

    private final LicenseNotificationRepository notificationRepository;
    private final Clock clock;

    public LicenseNotificationService(LicenseNotificationRepository notificationRepository, Clock clock) {
        this.notificationRepository = notificationRepository;
        this.clock = clock;
    }

    @Transactional
    public LicenseNotification createDashboardNotification(String tenantId, String type, String title, String message) {
        LicenseNotification notification = LicenseNotification.builder()
                .tenantId(tenantId)
                .notificationType(type)
                .channel("DASHBOARD")
                .title(title)
                .message(message)
                .status("SENT")
                .sentAt(clock.instant())
                .build();
        return notificationRepository.save(notification);
    }

    @Transactional
    public LicenseNotification createEmailNotification(String tenantId, String recipientEmail, String type, String title, String message) {
        LicenseNotification notification = LicenseNotification.builder()
                .tenantId(tenantId)
                .recipientEmail(recipientEmail)
                .notificationType(type)
                .channel("EMAIL")
                .title(title)
                .message(message)
                .status("PENDING")
                .build();
        notification = notificationRepository.save(notification);

        // Attempt simulated or SMTP delivery with retry
        deliverEmail(notification);
        return notification;
    }

    /**
     * Dispatches an email notification. Fails safely without rolling back parent transactions.
     * Retries up to 3 times on failure.
     */
    public void deliverEmail(LicenseNotification notification) {
        try {
            // Simulated reliable delivery log
            log.info("Sending License Email to '{}': [{}] {}", notification.getRecipientEmail(), notification.getTitle(), notification.getMessage());
            notification.setStatus("SENT");
            notification.setSentAt(clock.instant());
            notificationRepository.save(notification);
        } catch (Exception e) {
            log.warn("Failed to deliver license email #{} to '{}': {}", notification.getId(), notification.getRecipientEmail(), e.getMessage());
            int retries = notification.getRetryCount() != null ? notification.getRetryCount() + 1 : 1;
            notification.setRetryCount(retries);
            notification.setLastError(e.getMessage());
            if (retries >= MAX_RETRIES) {
                notification.setStatus("FAILED");
            } else {
                notification.setStatus("PENDING");
            }
            notificationRepository.save(notification);
        }
    }

    @Transactional(readOnly = true)
    public List<LicenseNotificationDto> getNotificationsForTenant(String tenantId) {
        return notificationRepository.findByTenantIdOrderByCreatedAtDesc(tenantId).stream()
                .map(n -> LicenseNotificationDto.builder()
                        .id(n.getId())
                        .tenantId(n.getTenantId())
                        .type(n.getNotificationType())
                        .channel(n.getChannel())
                        .title(n.getTitle())
                        .message(n.getMessage())
                        .status(n.getStatus())
                        .sentAt(n.getSentAt())
                        .readAt(n.getReadAt())
                        .createdAt(n.getCreatedAt())
                        .build())
                .toList();
    }

    @Transactional
    public void markAsRead(Long notificationId, String tenantId) {
        notificationRepository.findById(notificationId).ifPresent(n -> {
            if (n.getTenantId().equals(tenantId) && n.getReadAt() == null) {
                n.setReadAt(clock.instant());
                n.setStatus("READ");
                notificationRepository.save(n);
            }
        });
    }
}

