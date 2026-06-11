package com.monoflexia.integration;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessagePreparator;

import jakarta.mail.internet.MimeMessage;
import java.io.InputStream;

/**
 * Replaces JavaMailSender with a no-op for integration tests that do not
 * need to assert on sent emails (DynamicEntityIT, DynamicRecordIT, SecurityFilterIT).
 * AuthControllerIT uses GreenMail directly and must NOT import this config.
 */
@TestConfiguration
public class MockMailConfig {

    @Bean
    @Primary
    public JavaMailSender noOpMailSender() {
        return new JavaMailSender() {
            @Override public MimeMessage createMimeMessage() { return null; }
            @Override public MimeMessage createMimeMessage(InputStream contentStream) { return null; }
            @Override public void send(MimeMessage mimeMessage) {}
            @Override public void send(MimeMessage... mimeMessages) {}
            @Override public void send(MimeMessagePreparator mimeMessagePreparator) {}
            @Override public void send(MimeMessagePreparator... mimeMessagePreparators) {}
            @Override public void send(SimpleMailMessage simpleMessage) {}
            @Override public void send(SimpleMailMessage... simpleMessages) {}
        };
    }
}
