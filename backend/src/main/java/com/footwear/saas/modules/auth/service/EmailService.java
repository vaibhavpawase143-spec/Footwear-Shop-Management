package com.footwear.saas.modules.auth.service;

public interface EmailService {

    void sendPasswordResetEmail(String toEmail, String resetLink);

    void sendVerificationEmail(String toEmail, String verificationToken);

    void sendReportEmailWithAttachment(
            String toEmail,
            String subject,
            String body,
            String attachmentFilename,
            String attachmentContentType,
            byte[] attachmentBytes
    );

    default boolean isConfigured() {
        return false;
    }
}


