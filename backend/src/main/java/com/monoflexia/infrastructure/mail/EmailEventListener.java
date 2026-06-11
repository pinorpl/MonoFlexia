package com.monoflexia.infrastructure.mail;

import com.monoflexia.user.domain.event.UserRegisteredEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends the verification email only after the registration transaction commits.
 * This ensures no email is sent if the DB write fails, and no rollback happens
 * if the SMTP call fails after a successful registration.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EmailEventListener {

    private final EmailService emailService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onUserRegistered(UserRegisteredEvent event) {
        try {
            emailService.sendVerificationEmail(event.email(), event.username(), event.verificationUrl());
        } catch (Exception e) {
            // Log but don't propagate — the user is already registered; resend can be a future feature
            log.error("MAIL_SEND_FAILED userId={} reason={}", event.userId(), e.getMessage());
        }
    }
}
