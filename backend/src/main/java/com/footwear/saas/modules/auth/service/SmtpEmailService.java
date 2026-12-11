package com.footwear.saas.modules.auth.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * Production SMTP implementation of {@link EmailService} backed by Spring's {@link JavaMailSender}.
 * Active only under the {@code prod} profile; non-prod/test contexts continue using {@link LocalEmailService}.
 */
@Slf4j
@Service
@Profile("prod")
public class SmtpEmailService implements EmailService {

    private static final int MAX_ATTACHMENT_BYTES = 15 * 1024 * 1024;

    private final JavaMailSender mailSender;
    private final String fromAddress;
    private final String smtpHost;
    private final String smtpUsername;

    public SmtpEmailService(JavaMailSender mailSender, String fromAddress) {
        this(mailSender, fromAddress, "smtp.configured.test", "smtp-user");
    }

    @Autowired
    public SmtpEmailService(
            JavaMailSender mailSender,
            @Value("${app.mail.from:no-reply@footwear.saas}") String fromAddress,
            @Value("${spring.mail.host:localhost}") String smtpHost,
            @Value("${spring.mail.username:}") String smtpUsername
    ) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
        this.smtpHost = smtpHost;
        this.smtpUsername = smtpUsername;
    }

    @Override
    public boolean isConfigured() {
        return StringUtils.hasText(smtpHost)
                && !"localhost".equalsIgnoreCase(smtpHost.trim())
                && !"127.0.0.1".equalsIgnoreCase(smtpHost.trim())
                && StringUtils.hasText(smtpUsername);
    }

    @Override
    public void sendPasswordResetEmail(String toEmail, String resetLink) {
        validateRecipient(toEmail);
        String subject = "Footwear SaaS - Password Reset Request";
        String body = "Please click the following link to reset your password:\n\n" + resetLink;
        sendMessage(toEmail, subject, body, null, null, null);
        log.info("[SMTP-EMAIL-ADAPTER] Sent password reset email to {}", maskEmail(toEmail));
    }

    @Override
    public void sendVerificationEmail(String toEmail, String verificationToken) {
        validateRecipient(toEmail);
        String subject = "Footwear SaaS - Verify Your Email Address";
        String body = "Your email verification token is: " + verificationToken;
        sendMessage(toEmail, subject, body, null, null, null);
        log.info("[SMTP-EMAIL-ADAPTER] Sent verification email to {}", maskEmail(toEmail));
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
        validateRecipient(toEmail);
        if (attachmentBytes == null || attachmentBytes.length == 0) {
            throw new IllegalArgumentException("Attachment payload cannot be empty");
        }
        if (attachmentBytes.length > MAX_ATTACHMENT_BYTES) {
            throw new IllegalArgumentException("Attachment exceeds maximum allowed size (15 MB)");
        }
        sendMessage(toEmail, subject, body, attachmentFilename, attachmentContentType, attachmentBytes);
        log.info("[SMTP-EMAIL-ADAPTER] Sent report email to {} with attachment {} ({} bytes)",
                maskEmail(toEmail), attachmentFilename, attachmentBytes.length);
    }

    private void sendMessage(
            String toEmail,
            String subject,
            String body,
            String attachmentFilename,
            String attachmentContentType,
            byte[] attachmentBytes
    ) {
        if (!isConfigured()) {
            log.warn("[SMTP-EMAIL-ADAPTER] SMTP not configured (host='{}'); skipping email dispatch to {}",
                    smtpHost, maskEmail(toEmail));
            return;
        }
        try {
            boolean hasAttachment = attachmentBytes != null && attachmentBytes.length > 0;
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, hasAttachment, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(toEmail.trim());
            helper.setSubject(subject != null ? subject : "");
            helper.setText(body != null ? body : "", false);

            if (hasAttachment) {
                String filename = (attachmentFilename != null && !attachmentFilename.isBlank())
                        ? attachmentFilename
                        : "report.bin";
                String contentType = (attachmentContentType != null && !attachmentContentType.isBlank())
                        ? attachmentContentType
                        : "application/octet-stream";
                helper.addAttachment(filename, new ByteArrayResource(attachmentBytes), contentType);
            }

            mailSender.send(mimeMessage);
        } catch (MessagingException ex) {
            throw new IllegalStateException("Failed to compose SMTP email message", ex);
        }
    }

    private void validateRecipient(String toEmail) {
        if (toEmail == null || !toEmail.contains("@")) {
            throw new IllegalArgumentException("Invalid recipient email address");
        }
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        String[] parts = email.split("@", 2);
        String name = parts[0];
        String domain = parts[1];
        String maskedName = name.length() > 2
                ? name.charAt(0) + "***" + name.charAt(name.length() - 1)
                : "***";
        return maskedName + "@" + domain;
    }
}
