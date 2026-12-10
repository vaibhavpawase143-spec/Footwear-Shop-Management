package com.footwear.saas.modules.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Primary
@Profile("!prod")
public class LocalEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(LocalEmailService.class);

    public record EmailDispatchRecord(String toEmail, String subject, String content, long timestamp) {}

    public record ReportEmailDispatchRecord(
            String toEmail,
            String subject,
            String body,
            String attachmentFilename,
            String attachmentContentType,
            byte[] attachmentBytes,
            long timestamp
    ) {}

    private final Map<String, EmailDispatchRecord> lastDispatchedEmails = new ConcurrentHashMap<>();
    private final Map<String, ReportEmailDispatchRecord> lastDispatchedReportEmails = new ConcurrentHashMap<>();
    private volatile boolean simulateDeliveryFailure = false;

    public void setSimulateDeliveryFailure(boolean simulate) {
        this.simulateDeliveryFailure = simulate;
    }

    @Override
    public void sendPasswordResetEmail(String toEmail, String resetLink) {
        if (simulateDeliveryFailure) {
            throw new RuntimeException("Simulated mail server delivery failure");
        }
        String maskedEmail = maskEmail(toEmail);
        String subject = "Footwear SaaS - Password Reset Request";
        String content = "Please click the following link to reset your password: " + resetLink;

        log.info("[LOCAL-EMAIL-ADAPTER] Password reset email queued for recipient: {}. Link has been securely generated.",
                maskedEmail);

        lastDispatchedEmails.put(toEmail.toLowerCase(), new EmailDispatchRecord(toEmail, subject, content, System.currentTimeMillis()));
    }

    @Override
    public void sendVerificationEmail(String toEmail, String verificationToken) {
        if (simulateDeliveryFailure) {
            throw new RuntimeException("Simulated mail server delivery failure");
        }
        String maskedEmail = maskEmail(toEmail);
        String subject = "Footwear SaaS - Verify Your Email Address";
        String content = "Your email verification token is: " + verificationToken;

        log.info("[LOCAL-EMAIL-ADAPTER] Verification email queued for recipient: {}.", maskedEmail);

        lastDispatchedEmails.put(toEmail.toLowerCase(), new EmailDispatchRecord(toEmail, subject, content, System.currentTimeMillis()));
    }

    @Override
    public void sendReportEmailWithAttachment(
            String toEmail,
            String subject,
            String body,
            String attachmentFilename,
            String attachmentContentType,
            byte[] attachmentBytes
    ) {
        if (simulateDeliveryFailure) {
            throw new RuntimeException("Simulated mail server delivery failure");
        }
        if (toEmail == null || !toEmail.contains("@")) {
            throw new IllegalArgumentException("Invalid recipient email address");
        }
        if (attachmentBytes == null || attachmentBytes.length == 0) {
            throw new IllegalArgumentException("Attachment payload cannot be empty");
        }
        if (attachmentBytes.length > 15 * 1024 * 1024) {
            throw new IllegalArgumentException("Attachment exceeds maximum allowed size (15 MB)");
        }

        String maskedEmail = maskEmail(toEmail);
        log.info("[LOCAL-EMAIL-ADAPTER] Scheduled report email sent to recipient: {} with attachment: {} ({} bytes, mime: {})",
                maskedEmail, attachmentFilename, attachmentBytes.length, attachmentContentType);

        lastDispatchedReportEmails.put(toEmail.toLowerCase(), new ReportEmailDispatchRecord(
                toEmail,
                subject,
                body,
                attachmentFilename,
                attachmentContentType,
                attachmentBytes,
                System.currentTimeMillis()
        ));
    }

    public ReportEmailDispatchRecord getLastDispatchedReportEmail(String email) {
        if (email == null) {
            return null;
        }
        return lastDispatchedReportEmails.get(email.toLowerCase());
    }

    public EmailDispatchRecord getLastDispatchedEmail(String email) {
        if (email == null) {
            return null;
        }
        return lastDispatchedEmails.get(email.toLowerCase());
    }

    public void clearDispatches() {
        lastDispatchedEmails.clear();
        lastDispatchedReportEmails.clear();
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        String[] parts = email.split("@");
        String name = parts[0];
        String domain = parts[1];
        String maskedName = name.length() > 2
                ? name.charAt(0) + "***" + name.charAt(name.length() - 1)
                : "***";
        return maskedName + "@" + domain;
    }
}

