package com.footwear.saas.modules.auth;

import com.footwear.saas.modules.auth.service.SmtpEmailService;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SmtpEmailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    private SmtpEmailService smtpEmailService;

    @BeforeEach
    void setUp() {
        smtpEmailService = new SmtpEmailService(mailSender, "noreply@footwear.saas");
    }

    @Test
    @DisplayName("Sends password reset and verification emails via JavaMailSender")
    void sendsTransactionalEmails() throws Exception {
        MimeMessage resetMime = new MimeMessage(Session.getInstance(new Properties()));
        MimeMessage verifyMime = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(resetMime, verifyMime);

        smtpEmailService.sendPasswordResetEmail("owner@shop.com", "https://app.test/reset?t=123");
        smtpEmailService.sendVerificationEmail("owner@shop.com", "tok-abc");

        verify(mailSender, org.mockito.Mockito.times(2)).send(any(MimeMessage.class));
        assertThat(verifyMime.getSubject()).contains("Verify Your Email");
    }

    @Test
    @DisplayName("Sends scheduled report email with attachment and enforces validation")
    void sendsReportWithAttachmentAndValidatesPayload() throws Exception {
        MimeMessage mime = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mime);

        smtpEmailService.sendReportEmailWithAttachment(
                "owner@shop.com",
                "Daily Sales",
                "Attached report",
                "sales.pdf",
                "application/pdf",
                new byte[]{1, 2, 3, 4}
        );

        verify(mailSender).send(mime);
        assertThat(mime.getSubject()).isEqualTo("Daily Sales");

        assertThatThrownBy(() -> smtpEmailService.sendReportEmailWithAttachment(
                "invalid-email", "S", "B", "a.pdf", "application/pdf", new byte[]{1}))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> smtpEmailService.sendReportEmailWithAttachment(
                "owner@shop.com", "S", "B", "a.pdf", "application/pdf", new byte[0]))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> smtpEmailService.sendReportEmailWithAttachment(
                "owner@shop.com", "S", "B", "a.pdf", "application/pdf", new byte[15 * 1024 * 1024 + 1]))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
